package app.yechan.oneday.domain.auth.dto

import app.yechan.oneday.domain.user.dto.UserResponse
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotNull
import jakarta.validation.constraints.Pattern
import jakarta.validation.constraints.Size
import java.time.Instant

data class AppleSignInRequest(
    @field:NotBlank @field:Size(max = 4096) val identityToken: String,
    @field:NotBlank @field:Size(max = 128) val nonce: String,
    @field:Size(max = 200) val name: String? = null,
) {
    override fun toString() = "AppleSignInRequest(***)"
}

data class DevSignInRequest(
    @field:NotNull @field:Pattern(regexp = "[a-z0-9-]{1,40}") val key: String?,
)

data class SessionResponse(
    val token: String,
    val expiresAt: Instant,
    val user: UserResponse,
    val isNewUser: Boolean,
) {
    override fun toString() = "SessionResponse(expiresAt=$expiresAt, user=${user.id}, isNewUser=$isNewUser)"
}

class IssuedSession(
    val token: String,
    val expiresAt: Instant,
) {
    override fun toString() = "IssuedSession(expiresAt=$expiresAt)"
}
