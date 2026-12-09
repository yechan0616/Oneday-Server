package app.yechan.oneday.support

import app.yechan.oneday.global.error.BusinessException
import app.yechan.oneday.global.error.ErrorCode
import app.yechan.oneday.global.error.GlobalExceptionHandler
import app.yechan.oneday.global.security.BearerTokenAuthenticator
import app.yechan.oneday.global.security.ProblemDetailSecurityHandler
import app.yechan.oneday.global.security.SecurityConfig
import jakarta.validation.Valid
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.NotBlank
import org.apache.catalina.connector.ClientAbortException
import org.hibernate.exception.ConstraintViolationException
import org.hibernate.exception.ConstraintViolationException.ConstraintKind
import org.springframework.boot.test.context.TestConfiguration
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Import
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.http.HttpStatus
import org.springframework.security.authentication.TestingAuthenticationToken
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import java.io.IOException
import java.sql.SQLException
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

val FIXED_INSTANT: Instant = Instant.parse("2026-01-01T00:00:00Z")

const val USER_TOKEN = "probe-user-token"

@TestConfiguration(proxyBeanMethods = false)
@Import(GlobalExceptionHandler::class, SecurityConfig::class, ProblemDetailSecurityHandler::class)
class WebLayerTestConfig {
    @Bean
    fun clock(): Clock = Clock.fixed(FIXED_INSTANT, ZoneOffset.UTC)

    @Bean
    fun probeAuthenticator() =
        BearerTokenAuthenticator { token ->
            if (token ==
                USER_TOKEN
            ) {
                TestingAuthenticationToken("user", null, "ROLE_${SecurityConfig.USER_ROLE}")
            } else {
                null
            }
        }
}

enum class ProbeErrorCode(
    override val status: HttpStatus,
    override val message: String,
) : ErrorCode {
    PROBE_NOT_FOUND(HttpStatus.NOT_FOUND, "Probe was not found."),
    ;

    override val code: String get() = name
}

data class ProbeRequest(
    @field:NotBlank val title: String,
)

@RestController
@RequestMapping("/api/v1/probe")
class ProbeController {
    @GetMapping
    fun probe(): String = "probe"

    @PostMapping
    fun create(
        @Valid @RequestBody request: ProbeRequest,
    ): String = request.title

    @GetMapping("/business")
    fun business(): Nothing = throw BusinessException(ProbeErrorCode.PROBE_NOT_FOUND)

    @GetMapping("/boom")
    fun boom(): Nothing = throw IllegalStateException("secret internal detail")

    @GetMapping("/constraint")
    fun constraint(
        @RequestParam kind: ConstraintKind,
    ): Nothing =
        throw DataIntegrityViolationException(
            "violated",
            ConstraintViolationException("violated", SQLException("violated"), kind, "probe_constraint"),
        )

    @GetMapping("/abort")
    fun abort(): Nothing = throw ClientAbortException(IOException("Broken pipe"))

    @GetMapping("/page")
    fun page(
        @RequestParam @Min(1) page: Int,
    ): Int = page
}
