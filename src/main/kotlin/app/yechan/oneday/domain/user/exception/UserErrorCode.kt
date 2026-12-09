package app.yechan.oneday.domain.user.exception

import app.yechan.oneday.global.error.ErrorCode
import org.springframework.http.HttpStatus

enum class UserErrorCode(
    override val status: HttpStatus,
    override val message: String,
) : ErrorCode {
    USER_NOT_FOUND(HttpStatus.NOT_FOUND, "User was not found."),
    USER_NAME_INVALID(HttpStatus.BAD_REQUEST, "Name must be 1 to 20 characters without control characters."),
    ;

    override val code: String get() = name
}
