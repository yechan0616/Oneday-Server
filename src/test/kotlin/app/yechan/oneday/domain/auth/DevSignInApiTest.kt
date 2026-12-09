package app.yechan.oneday.domain.auth

import app.yechan.oneday.support.IntegrationTest
import org.junit.jupiter.api.Test
import org.springframework.http.MediaType
import org.springframework.test.context.TestPropertySource
import org.springframework.test.web.servlet.post
import kotlin.test.assertEquals

@TestPropertySource(properties = ["app.auth.dev-sign-in.enabled=true"])
class DevSignInApiTest : IntegrationTest() {
    @Test
    fun `개발 로그인은 dev 접두사가 붙은 sub으로 같은 사용자에 로그인한다`() {
        signIn("demo").andExpect {
            status { isOk() }
            jsonPath("$.isNewUser") { value(true) }
            jsonPath("$.user.name") { value(null) }
        }
        signIn("demo").andExpect {
            status { isOk() }
            jsonPath("$.isNewUser") { value(false) }
        }

        assertEquals(listOf("dev:demo"), jdbc.queryForList("select apple_sub from app_user", String::class.java))
    }

    @Test
    fun `키는 소문자 영문, 숫자, 하이픈 1~40자만 받는다`() {
        listOf("""{}""", """{"key":""}""", """{"key":"Demo"}""", """{"key":"${"a".repeat(41)}"}""").forEach { body ->
            mockMvc
                .post("/api/v1/auth/dev") {
                    contentType = MediaType.APPLICATION_JSON
                    content = body
                }.andExpect {
                    status { isBadRequest() }
                    jsonPath("$.code") { value("INVALID_INPUT") }
                }
        }
    }

    private fun signIn(key: String) =
        mockMvc.post("/api/v1/auth/dev") {
            contentType = MediaType.APPLICATION_JSON
            content = json.writeValueAsString(mapOf("key" to key))
        }
}
