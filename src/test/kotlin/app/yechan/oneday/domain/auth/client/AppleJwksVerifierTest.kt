package app.yechan.oneday.domain.auth.client

import app.yechan.oneday.domain.auth.config.AuthProperties
import app.yechan.oneday.domain.auth.exception.AuthErrorCode
import app.yechan.oneday.global.error.BusinessException
import com.nimbusds.jose.JWSAlgorithm
import com.nimbusds.jose.JWSHeader
import com.nimbusds.jose.crypto.RSASSASigner
import com.nimbusds.jose.jwk.JWKSet
import com.nimbusds.jose.jwk.RSAKey
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator
import com.nimbusds.jwt.JWTClaimsSet
import com.nimbusds.jwt.SignedJWT
import org.junit.jupiter.api.Test
import org.springframework.http.HttpMethod
import org.springframework.http.MediaType
import org.springframework.test.web.client.ExpectedCount
import org.springframework.test.web.client.MockRestServiceServer
import org.springframework.test.web.client.match.MockRestRequestMatchers.method
import org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo
import org.springframework.test.web.client.response.MockRestResponseCreators.withServerError
import org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess
import org.springframework.web.client.RestTemplate
import java.net.URI
import java.security.MessageDigest
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset
import java.util.Date
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class AppleJwksVerifierTest {
    private val now = Instant.parse("2026-12-09T01:00:00Z")
    private val appleKey = rsaKey("apple-1")
    private val rest = RestTemplate()
    private val server = MockRestServiceServer.bindTo(rest).build()
    private val verifier =
        AppleJwksVerifier(
            AuthProperties.Apple(listOf(AUDIENCE, "app.yechan.oneday"), URI.create(JWKS_URI)),
            Clock.fixed(now, ZoneOffset.UTC),
            rest,
        )

    @Test
    fun `Apple 키로 서명하고 iss, aud, exp, nonce가 맞으면 sub을 돌려준다`() {
        servesJwks()

        assertEquals("apple-sub-1", verifier.verify(token(), RAW_NONCE))
        assertEquals("apple-sub-1", verifier.verify(token(audience = "app.yechan.oneday"), RAW_NONCE))
    }

    @Test
    fun `다른 키로 서명했거나 Apple에 없는 kid면 거부한다`() {
        servesJwks()

        assertInvalid(token(signer = rsaKey("apple-1")))
        assertInvalid(token(signer = rsaKey("unknown-kid")))
    }

    @Test
    fun `iss, aud가 다르거나 만료됐으면 거부한다`() {
        servesJwks()

        assertInvalid(token(issuer = "https://evil.example"))
        assertInvalid(token(audience = "com.other.app"))
        assertInvalid(token(expiresAt = now.minus(Duration.ofMinutes(2))))
    }

    @Test
    fun `nonce가 다르거나 없거나 원문 그대로면 거부한다`() {
        servesJwks()

        assertInvalid(token(nonce = sha256Hex("other-nonce")))
        assertInvalid(token(nonce = null))
        assertInvalid(token(nonce = RAW_NONCE))
    }

    @Test
    fun `sub이 없거나 형식이 틀린 토큰은 거부한다`() {
        servesJwks()

        assertInvalid(token(subject = null))
        assertInvalid("not-a-jwt")
    }

    @Test
    fun `Apple 공개키를 받지 못하면 AUTH_APPLE_UNAVAILABLE`() {
        server
            .expect(ExpectedCount.manyTimes(), requestTo(JWKS_URI))
            .andExpect(method(HttpMethod.GET))
            .andRespond(withServerError())

        val error = assertFailsWith<BusinessException> { verifier.verify(token(), RAW_NONCE) }

        assertEquals(AuthErrorCode.AUTH_APPLE_UNAVAILABLE, error.errorCode)
    }

    private fun servesJwks() {
        server
            .expect(ExpectedCount.manyTimes(), requestTo(JWKS_URI))
            .andExpect(method(HttpMethod.GET))
            .andRespond(withSuccess(JWKSet(appleKey.toPublicJWK()).toString(), MediaType.APPLICATION_JSON))
    }

    private fun assertInvalid(token: String) {
        val error = assertFailsWith<BusinessException> { verifier.verify(token, RAW_NONCE) }
        assertEquals(AuthErrorCode.AUTH_APPLE_TOKEN_INVALID, error.errorCode)
    }

    private fun token(
        signer: RSAKey = appleKey,
        issuer: String = ISSUER,
        audience: String = AUDIENCE,
        subject: String? = "apple-sub-1",
        expiresAt: Instant = now.plus(Duration.ofMinutes(10)),
        nonce: String? = sha256Hex(RAW_NONCE),
    ): String {
        val claims =
            JWTClaimsSet
                .Builder()
                .issuer(issuer)
                .audience(audience)
                .subject(subject)
                .issueTime(Date.from(now.minus(Duration.ofMinutes(1))))
                .expirationTime(Date.from(expiresAt))
                .claim("nonce", nonce)
                .build()
        val header = JWSHeader.Builder(JWSAlgorithm.RS256).keyID(signer.keyID).build()
        return SignedJWT(header, claims).apply { sign(RSASSASigner(signer)) }.serialize()
    }

    private fun rsaKey(kid: String): RSAKey = RSAKeyGenerator(2048).keyID(kid).generate()

    private fun sha256Hex(value: String): String =
        MessageDigest.getInstance("SHA-256").digest(value.toByteArray()).toHexString()

    private companion object {
        const val JWKS_URI = "https://apple.test/auth/keys"
        const val ISSUER = "https://appleid.apple.com"
        const val AUDIENCE = "host.exp.Exponent"
        const val RAW_NONCE = "raw-nonce-1"
    }
}
