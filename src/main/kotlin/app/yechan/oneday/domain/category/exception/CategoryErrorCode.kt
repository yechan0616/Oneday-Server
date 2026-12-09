package app.yechan.oneday.domain.category.exception

import app.yechan.oneday.global.error.ErrorCode
import org.springframework.http.HttpStatus

enum class CategoryErrorCode(
    override val status: HttpStatus,
    override val message: String,
) : ErrorCode {
    CATEGORY_NOT_FOUND(HttpStatus.NOT_FOUND, "Category was not found."),
    CATEGORY_NAME_INVALID(
        HttpStatus.BAD_REQUEST,
        "Category name must be 1 to 20 characters without control characters.",
    ),
    CATEGORY_NAME_TAKEN(HttpStatus.CONFLICT, "A category with this name already exists."),
    CATEGORY_IN_USE(HttpStatus.CONFLICT, "Category is used by transactions or subscriptions."),
    CATEGORY_LIMIT_REACHED(HttpStatus.CONFLICT, "Category limit reached."),
    ;

    override val code: String get() = name
}
