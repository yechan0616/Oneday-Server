package app.yechan.oneday.support

import app.yechan.oneday.domain.auth.client.AppleIdentityVerifier
import app.yechan.oneday.domain.auth.exception.AuthErrorCode
import app.yechan.oneday.global.error.BusinessException
import org.springframework.boot.test.context.TestConfiguration
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Primary
import java.util.concurrent.ConcurrentHashMap

@TestConfiguration(proxyBeanMethods = false)
class FakeAppleIdentityConfiguration {
    @Bean
    @Primary
    fun fakeAppleIdentity() = FakeAppleIdentity()
}

class FakeAppleIdentity : AppleIdentityVerifier {
    private data class Accepted(
        val sub: String,
        val nonce: String,
    )

    private val accepted = ConcurrentHashMap<String, Accepted>()

    @Volatile
    private var isUnavailable = false

    fun accept(
        token: String,
        sub: String,
        nonce: String,
    ) {
        accepted[token] = Accepted(sub, nonce)
    }

    fun goDown() {
        isUnavailable = true
    }

    fun reset() {
        accepted.clear()
        isUnavailable = false
    }

    override fun verify(
        identityToken: String,
        rawNonce: String,
    ): String {
        if (isUnavailable) throw BusinessException(AuthErrorCode.AUTH_APPLE_UNAVAILABLE)
        val match = accepted[identityToken]?.takeIf { it.nonce == rawNonce }
        return match?.sub ?: throw BusinessException(AuthErrorCode.AUTH_APPLE_TOKEN_INVALID)
    }
}
