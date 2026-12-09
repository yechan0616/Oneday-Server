package app.yechan.oneday.domain.auth.exception

import app.yechan.oneday.global.error.ErrorCode
import org.springframework.http.HttpStatus

enum class AuthErrorCode(
    override val status: HttpStatus,
    override val message: String,
) : ErrorCode {
    AUTH_APPLE_TOKEN_INVALID(HttpStatus.UNAUTHORIZED, "Apple identity token is invalid."),
    AUTH_APPLE_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "Apple sign-in is temporarily unavailable."),
    ;

    override val code: String get() = name
}
