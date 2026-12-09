package app.yechan.oneday

import app.yechan.oneday.support.IntegrationTest
import org.junit.jupiter.api.Test
import org.springframework.test.web.servlet.get

class OnedayApplicationTests : IntegrationTest() {
    @Test
    fun `헬스 체크는 인증 없이 UP을 반환한다`() {
        mockMvc.get("/actuator/health").andExpect {
            status { isOk() }
            jsonPath("$.status") { value("UP") }
        }
    }

    @Test
    fun `사용자 경로는 토큰 없이 401을 반환한다`() {
        listOf("/api/v1/me", "/api/v1/home", "/api/v1/transactions/$SOME_ID").forEach { path ->
            mockMvc.get(path).andExpect {
                status { isUnauthorized() }
                jsonPath("$.code") { value("UNAUTHORIZED") }
            }
        }
    }

    @Test
    fun `test 프로필에서는 OpenAPI 명세를 제공한다`() {
        mockMvc.get("/v3/api-docs").andExpect {
            status { isOk() }
        }
    }

    private companion object {
        const val SOME_ID = "0193e000-0000-7000-8000-000000000000"
    }
}
