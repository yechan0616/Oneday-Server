package app.yechan.oneday.global.security

import app.yechan.oneday.support.ProbeController
import app.yechan.oneday.support.USER_TOKEN
import app.yechan.oneday.support.WebLayerTestConfig
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest
import org.springframework.context.annotation.Import
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.options
import org.springframework.test.web.servlet.post

@WebMvcTest(controllers = [ProbeController::class])
@ActiveProfiles("test")
@Import(WebLayerTestConfig::class)
class SecurityConfigTest(
    @Autowired private val mockMvc: MockMvc,
) {
    @Test
    fun `API는 토큰이 없으면 Problem Details 401을 반환한다`() {
        mockMvc.get("/api/v1/probe").andExpect {
            status { isUnauthorized() }
            content { contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON) }
            jsonPath("$.code") { value("UNAUTHORIZED") }
        }
    }

    @Test
    fun `사용자 토큰으로 API를 호출할 수 있다`() {
        mockMvc
            .get("/api/v1/probe") {
                header(HttpHeaders.AUTHORIZATION, "Bearer $USER_TOKEN")
            }.andExpect {
                status { isOk() }
            }
    }

    @Test
    fun `알 수 없는 토큰과 Bearer가 아닌 헤더는 인증되지 않는다`() {
        listOf("Bearer unknown", "Bearer ", "Basic $USER_TOKEN", USER_TOKEN).forEach { value ->
            mockMvc
                .get("/api/v1/probe") {
                    header(HttpHeaders.AUTHORIZATION, value)
                }.andExpect {
                    status { isUnauthorized() }
                }
        }
    }

    @Test
    fun `Apple 로그인과 개발 로그인은 토큰 없이 들어온다`() {
        listOf("/api/v1/auth/apple", "/api/v1/auth/dev").forEach { path ->
            mockMvc.post(path).andExpect {
                status { isNotFound() }
            }
        }
    }

    @Test
    fun `로그인 경로라도 POST 이외의 메서드는 거부한다`() {
        mockMvc.get("/api/v1/auth/apple").andExpect {
            status { isUnauthorized() }
        }
        mockMvc
            .get("/api/v1/auth/apple") {
                header(HttpHeaders.AUTHORIZATION, "Bearer $USER_TOKEN")
            }.andExpect {
                status { isForbidden() }
            }
    }

    @Test
    fun `로그아웃은 토큰이 필요하다`() {
        mockMvc.post("/api/v1/auth/sign-out").andExpect {
            status { isUnauthorized() }
        }
    }

    @Test
    fun `api 밖의 정해지지 않은 경로는 토큰이 있어도 거부한다`() {
        mockMvc
            .get("/internal/other") {
                header(HttpHeaders.AUTHORIZATION, "Bearer $USER_TOKEN")
            }.andExpect {
                status { isForbidden() }
            }
    }

    @Test
    fun `CORS preflight는 허용하지 않는다`() {
        mockMvc
            .options("/api/v1/probe") {
                header(HttpHeaders.ORIGIN, "https://evil.example")
                header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET")
            }.andExpect {
                header { doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN) }
            }
    }

    @Test
    fun `보안 헤더가 기본으로 포함된다`() {
        mockMvc.get("/api/v1/probe").andExpect {
            header { string("X-Content-Type-Options", "nosniff") }
            header { exists("X-Frame-Options") }
        }
    }
}
