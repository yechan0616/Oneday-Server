package app.yechan.oneday.domain.auth.config

import app.yechan.oneday.domain.auth.client.AppleIdentityVerifier
import app.yechan.oneday.domain.auth.client.AppleJwksVerifier
import org.springframework.boot.context.properties.ConfigurationProperties
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.http.client.SimpleClientHttpRequestFactory
import org.springframework.web.client.RestTemplate
import java.net.URI
import java.time.Clock
import java.time.Duration

@Configuration(proxyBeanMethods = false)
class AuthConfig {
    @Bean
    fun appleIdentityVerifier(
        properties: AuthProperties,
        clock: Clock,
    ): AppleIdentityVerifier {
        val requestFactory =
            SimpleClientHttpRequestFactory().apply {
                setConnectTimeout(CONNECT_TIMEOUT)
                setReadTimeout(READ_TIMEOUT)
            }
        return AppleJwksVerifier(properties.apple, clock, RestTemplate(requestFactory))
    }

    private companion object {
        val CONNECT_TIMEOUT: Duration = Duration.ofSeconds(3)
        val READ_TIMEOUT: Duration = Duration.ofSeconds(5)
    }
}

@ConfigurationProperties(prefix = "app.auth")
data class AuthProperties(
    val session: SessionPolicy,
    val apple: Apple,
) {
    data class SessionPolicy(
        val idleTimeout: Duration,
        val absoluteTimeout: Duration,
    ) {
        init {
            require(!idleTimeout.isNegative && !idleTimeout.isZero) { "Session idle timeout must be positive" }
            require(idleTimeout <= absoluteTimeout) { "Session idle timeout must not exceed the absolute timeout" }
        }
    }

    data class Apple(
        val audiences: List<String>,
        val jwksUri: URI,
    ) {
        init {
            require(audiences.isNotEmpty()) { "At least one Apple audience is required" }
            require(audiences.none { it.isBlank() || it.contains('*') }) { "Apple audiences must be exact bundle IDs" }
        }
    }
}
