package app.yechan.oneday.domain.user

import app.yechan.oneday.support.IntegrationTest
import app.yechan.oneday.support.asUser
import org.junit.jupiter.api.Test
import org.springframework.http.MediaType
import org.springframework.test.web.servlet.delete
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.patch
import java.util.UUID
import kotlin.test.assertEquals

class MeApiTest : IntegrationTest() {
    @Test
    fun `내 정보는 id, 이름, 가입 시각만 준다`() {
        val userId = createUser(name = "Demo", appleSub = "apple-secret")

        mockMvc.get("/api/v1/me") { with(asUser(userId)) }.andExpect {
            status { isOk() }
            jsonPath("$.id") { value(userId.toString()) }
            jsonPath("$.name") { value("Demo") }
            jsonPath("$.createdAt") { exists() }
            jsonPath("$.appleSub") { doesNotExist() }
        }
    }

    @Test
    fun `이름은 앞뒤 공백을 빼고 바꾸며 이름이 없던 사용자도 정할 수 있다`() {
        val userId = createUser(name = null)

        rename(userId, "  Yechan  ").andExpect {
            status { isOk() }
            jsonPath("$.name") { value("Yechan") }
        }
    }

    @Test
    fun `이름이 비었거나 20자를 넘거나 제어 문자가 있으면 USER_NAME_INVALID`() {
        val userId = createUser()

        listOf(" ", "a".repeat(21), "Ye\nchan").forEach { name ->
            rename(userId, name).andExpect {
                status { isBadRequest() }
                jsonPath("$.code") { value("USER_NAME_INVALID") }
            }
        }
        mockMvc
            .patch("/api/v1/me") {
                with(asUser(userId))
                contentType = MediaType.APPLICATION_JSON
                content = "{}"
            }.andExpect {
                status { isBadRequest() }
                jsonPath("$.code") { value("INVALID_INPUT") }
            }
    }

    @Test
    fun `탈퇴하면 그 사용자와 세션만 지워진다`() {
        val leaving = createUser()
        val staying = createUser()
        listOf(leaving, staying).forEach { insertSession(it) }

        mockMvc.delete("/api/v1/me") { with(asUser(leaving)) }.andExpect { status { isNoContent() } }

        assertEquals(listOf(staying), jdbc.queryForList("select id from app_user", UUID::class.java))
        assertEquals(listOf(staying), jdbc.queryForList("select user_id from user_session", UUID::class.java))
    }

    @Test
    fun `principal의 사용자가 없으면 USER_NOT_FOUND`() {
        val missing = UUID.randomUUID()

        mockMvc.get("/api/v1/me") { with(asUser(missing)) }.andExpect {
            status { isNotFound() }
            jsonPath("$.code") { value("USER_NOT_FOUND") }
        }
        mockMvc.delete("/api/v1/me") { with(asUser(missing)) }.andExpect {
            status { isNotFound() }
            jsonPath("$.code") { value("USER_NOT_FOUND") }
        }
    }

    @Test
    fun `토큰 없이 내 정보 경로는 401`() {
        mockMvc.get("/api/v1/me").andExpect { status { isUnauthorized() } }
        mockMvc.delete("/api/v1/me").andExpect { status { isUnauthorized() } }
    }

    private fun rename(
        userId: UUID,
        name: String,
    ) = mockMvc.patch("/api/v1/me") {
        with(asUser(userId))
        contentType = MediaType.APPLICATION_JSON
        content = json.writeValueAsString(mapOf("name" to name))
    }

    private fun insertSession(userId: UUID) {
        jdbc.update(
            """
            insert into user_session (id, user_id, token_hash, last_used_at, expires_at, created_at, updated_at)
            values (?, ?, sha256(convert_to(?, 'UTF8')), now(), now() + interval '1 day', now(), now())
            """.trimIndent(),
            UUID.randomUUID(),
            userId,
            userId.toString(),
        )
    }
}
