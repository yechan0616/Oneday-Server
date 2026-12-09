package app.yechan.oneday.domain.auth.client

import app.yechan.oneday.domain.auth.config.AuthProperties
import app.yechan.oneday.domain.auth.exception.AuthErrorCode
import app.yechan.oneday.global.error.BusinessException
import org.slf4j.LoggerFactory
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator
import org.springframework.security.oauth2.core.OAuth2Error
import org.springframework.security.oauth2.core.OAuth2TokenValidator
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm
import org.springframework.security.oauth2.jwt.BadJwtException
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.security.oauth2.jwt.JwtException
import org.springframework.security.oauth2.jwt.JwtIssuerValidator
import org.springframework.security.oauth2.jwt.JwtTimestampValidator
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder
import org.springframework.web.client.RestOperations
import java.security.MessageDigest
import java.time.Clock

class AppleJwksVerifier(
    private val properties: AuthProperties.Apple,
    clock: Clock,
    restOperations: RestOperations,
) : AppleIdentityVerifier {
    private val log = LoggerFactory.getLogger(javaClass)

    private val decoder =
        NimbusJwtDecoder
            .withJwkSetUri(properties.jwksUri.toString())
            .jwsAlgorithm(SignatureAlgorithm.RS256)
            .restOperations(restOperations)
            .build()
            .apply {
                setJwtValidator(
                    DelegatingOAuth2TokenValidator(
                        JwtTimestampValidator().apply { setClock(clock) },
                        JwtIssuerValidator(ISSUER),
                        audienceValidator(),
                    ),
                )
            }

    override fun verify(
        identityToken: String,
        rawNonce: String,
    ): String {
        val jwt =
            try {
                decoder.decode(identityToken)
            } catch (ex: BadJwtException) {
                throw invalid(ex)
            } catch (ex: JwtException) {
                log.warn("Apple public keys are unavailable: {}", ex.javaClass.simpleName)
                throw BusinessException(AuthErrorCode.AUTH_APPLE_UNAVAILABLE, cause = ex)
            }
        val nonce = jwt.getClaimAsString(NONCE) ?: throw invalid()
        if (!MessageDigest.isEqual(nonce.toByteArray(), sha256Hex(rawNonce).toByteArray())) throw invalid()
        return jwt.subject?.takeIf { it.isNotBlank() } ?: throw invalid()
    }

    private fun audienceValidator() =
        OAuth2TokenValidator<Jwt> { jwt ->
            if (jwt.audience.orEmpty().any { it in properties.audiences }) {
                OAuth2TokenValidatorResult.success()
            } else {
                OAuth2TokenValidatorResult.failure(OAuth2Error("invalid_token", "Unexpected audience", null))
            }
        }

    private fun invalid(cause: Throwable? = null) =
        BusinessException(AuthErrorCode.AUTH_APPLE_TOKEN_INVALID, cause = cause)

    private fun sha256Hex(value: String): String =
        MessageDigest.getInstance("SHA-256").digest(value.toByteArray()).toHexString()

    private companion object {
        const val ISSUER = "https://appleid.apple.com"
        const val NONCE = "nonce"
    }
}
