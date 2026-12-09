package app.yechan.oneday.domain.auth

import app.yechan.oneday.domain.auth.service.UserSessions
import app.yechan.oneday.support.IntegrationTest
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.test.web.servlet.MockHttpServletRequestDsl
import org.springframework.test.web.servlet.ResultActionsDsl
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.post
import java.sql.Timestamp
import java.time.Duration
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AuthApiTest : IntegrationTest() {
    @Autowired
    private lateinit var sessions: UserSessions

    @Test
    fun `처음 Apple로 로그인하면 사용자를 만들고 세션을 준다`() {
        fakeApple.accept(token = "t1", sub = "apple-1", nonce = "n1")

        val result =
            signIn("t1", "n1", name = " Yechan Kim ").andExpect {
                status { isOk() }
                header { string(HttpHeaders.CACHE_CONTROL, "no-store") }
                jsonPath("$.isNewUser") { value(true) }
                jsonPath("$.user.name") { value("Yechan Kim") }
                jsonPath("$.user.createdAt") { value(DEFAULT_NOW.toString()) }
                jsonPath("$.expiresAt") { value(DEFAULT_NOW.plus(Duration.ofDays(180)).toString()) }
            }
        val token = token(result)

        assertTrue(token.startsWith("od_"))
        me(token).andExpect {
            status { isOk() }
            jsonPath("$.name") { value("Yechan Kim") }
        }
        assertEquals("apple-1", jdbc.queryForObject("select apple_sub from app_user", String::class.java))
    }

    @Test
    fun `처음 로그인할 때만 기본 카테고리를 만든다`() {
        fakeApple.accept(token = "t1", sub = "apple-1", nonce = "n1")
        fakeApple.accept(token = "t2", sub = "apple-1", nonce = "n2")

        signIn("t1", "n1")
        signIn("t2", "n2")

        assertEquals(
            mapOf("EXPENSE" to 13, "INCOME" to 6),
            jdbc
                .queryForList("select type, count(*) as n from category group by type order by type")
                .associate { it["type"] as String to (it["n"] as Long).toInt() },
        )
    }

    @Test
    fun `같은 Apple 계정으로 다시 로그인하면 같은 사용자이고 이름은 바꾸지 않는다`() {
        fakeApple.accept(token = "t1", sub = "apple-1", nonce = "n1")
        fakeApple.accept(token = "t2", sub = "apple-1", nonce = "n2")
        val first = signIn("t1", "n1", name = "Yechan")

        signIn("t2", "n2", name = "Someone Else").andExpect {
            status { isOk() }
            jsonPath("$.isNewUser") { value(false) }
            jsonPath("$.user.id") { value(userId(first)) }
            jsonPath("$.user.name") { value("Yechan") }
        }
        assertEquals(1, jdbc.queryForObject("select count(*) from app_user", Int::class.java))
    }

    @Test
    fun `Apple 이름은 제어 문자와 앞뒤 공백을 지우고 20자로 자르며 비면 null이다`() {
        val cases =
            listOf(
                "  Kim\u0000 Yechan\n " to "Kim Yechan",
                "가".repeat(25) to "가".repeat(20),
                "   " to null,
                null to null,
            )
        cases.forEachIndexed { index, (raw, expected) ->
            fakeApple.accept(token = "t$index", sub = "apple-$index", nonce = "n")

            signIn("t$index", "n", name = raw).andExpect {
                status { isOk() }
                jsonPath("$.user.name") { value(expected) }
            }
        }
    }

    @Test
    fun `검증에 실패한 토큰은 AUTH_APPLE_TOKEN_INVALID이고 사용자를 만들지 않는다`() {
        fakeApple.accept(token = "t1", sub = "apple-1", nonce = "n1")

        listOf("unknown" to "n1", "t1" to "other-nonce").forEach { (token, nonce) ->
            signIn(token, nonce).andExpect {
                status { isUnauthorized() }
                jsonPath("$.code") { value("AUTH_APPLE_TOKEN_INVALID") }
            }
        }
        assertEquals(0, jdbc.queryForObject("select count(*) from app_user", Int::class.java))
    }

    @Test
    fun `Apple 공개키를 받을 수 없으면 AUTH_APPLE_UNAVAILABLE`() {
        fakeApple.goDown()

        signIn("t1", "n1").andExpect {
            status { isServiceUnavailable() }
            jsonPath("$.code") { value("AUTH_APPLE_UNAVAILABLE") }
        }
    }

    @Test
    fun `필드가 없거나 너무 길면 INVALID_INPUT`() {
        listOf(
            """{"nonce":"n1"}""",
            """{"identityToken":"t1"}""",
            """{"identityToken":" ","nonce":"n1"}""",
            """{"identityToken":"t1","nonce":"${"n".repeat(129)}"}""",
        ).forEach { body ->
            mockMvc
                .post("/api/v1/auth/apple") {
                    contentType = MediaType.APPLICATION_JSON
                    content = body
                }.andExpect {
                    status { isBadRequest() }
                    jsonPath("$.code") { value("INVALID_INPUT") }
                }
        }
    }

    @Test
    fun `세션 토큰은 SHA-256 해시로만 저장한다`() {
        val token = signInNew()

        assertEquals(
            1,
            jdbc.queryForObject(
                "select count(*) from user_session where token_hash = sha256(convert_to(?, 'UTF8'))",
                Int::class.java,
                token,
            ),
        )
        assertEquals(
            0,
            jdbc.queryForObject(
                "select count(*) from user_session where position(convert_to(?, 'UTF8') in token_hash) > 0",
                Int::class.java,
                token,
            ),
        )
    }

    @Test
    fun `로그아웃하면 그 토큰만 쓸 수 없다`() {
        fakeApple.accept(token = "t1", sub = "apple-1", nonce = "n1")
        fakeApple.accept(token = "t2", sub = "apple-1", nonce = "n2")
        val first = token(signIn("t1", "n1"))
        val second = token(signIn("t2", "n2"))

        mockMvc.post("/api/v1/auth/sign-out") { bearer(first) }.andExpect { status { isNoContent() } }

        me(first).andExpect { status { isUnauthorized() } }
        me(second).andExpect { status { isOk() } }
    }

    @Test
    fun `30일 동안 쓰지 않거나 180일이 지나면 세션이 만료된다`() {
        fakeApple.accept(token = "t1", sub = "apple-1", nonce = "n1")
        fakeApple.accept(token = "t2", sub = "apple-1", nonce = "n2")
        val idle = token(signIn("t1", "n1"))
        val active = token(signIn("t2", "n2"))

        repeat(6) {
            clock.advance(Duration.ofDays(29))
            me(active).andExpect { status { isOk() } }
        }
        me(idle).andExpect { status { isUnauthorized() } }

        clock.advance(Duration.ofDays(7))
        me(active).andExpect { status { isUnauthorized() } }
    }

    @Test
    fun `마지막 사용 시각은 5분에 한 번만 갱신한다`() {
        val token = signInNew()
        val created = lastUsedAt()

        clock.advance(Duration.ofMinutes(4))
        me(token)
        assertEquals(created, lastUsedAt())

        clock.advance(Duration.ofMinutes(1))
        me(token)
        assertEquals(created.plus(Duration.ofMinutes(5)), lastUsedAt())
    }

    @Test
    fun `만료된 세션 정리는 쓸 수 없는 세션만 지운다`() {
        val idle = signInNew()
        clock.advance(Duration.ofDays(20))
        val fresh = signInNew(sub = "apple-2")
        clock.advance(Duration.ofDays(10))

        assertEquals(1, sessions.deleteInactive())

        me(idle).andExpect { status { isUnauthorized() } }
        me(fresh).andExpect { status { isOk() } }
    }

    @Test
    fun `test 프로필에서는 개발 로그인 경로가 없다`() {
        mockMvc
            .post("/api/v1/auth/dev") {
                contentType = MediaType.APPLICATION_JSON
                content = """{"key":"demo"}"""
            }.andExpect {
                status { isNotFound() }
            }
    }

    private fun signInNew(sub: String = "apple-1"): String {
        fakeApple.accept(token = "token-$sub", sub = sub, nonce = "n")
        return token(signIn("token-$sub", "n"))
    }

    private fun signIn(
        identityToken: String,
        nonce: String,
        name: String? = null,
    ) = mockMvc.post("/api/v1/auth/apple") {
        contentType = MediaType.APPLICATION_JSON
        content = json.writeValueAsString(mapOf("identityToken" to identityToken, "nonce" to nonce, "name" to name))
    }

    private fun me(token: String) = mockMvc.get("/api/v1/me") { bearer(token) }

    private fun token(result: ResultActionsDsl): String = body(result)["token"].asString()

    private fun userId(result: ResultActionsDsl): String = body(result)["user"]["id"].asString()

    private fun body(result: ResultActionsDsl) = json.readTree(result.andReturn().response.contentAsString)

    private fun lastUsedAt() =
        checkNotNull(jdbc.queryForObject("select last_used_at from user_session", Timestamp::class.java)).toInstant()

    private fun MockHttpServletRequestDsl.bearer(token: String) {
        header(HttpHeaders.AUTHORIZATION, "Bearer $token")
    }
}
