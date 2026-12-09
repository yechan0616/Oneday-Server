package app.yechan.oneday.domain.transaction.exception

import app.yechan.oneday.global.error.ErrorCode
import org.springframework.http.HttpStatus

enum class TransactionErrorCode(
    override val status: HttpStatus,
    override val message: String,
) : ErrorCode {
    TRANSACTION_NOT_FOUND(HttpStatus.NOT_FOUND, "Transaction was not found."),
    TRANSACTION_RANGE_INVALID(
        HttpStatus.BAD_REQUEST,
        "Date range must start before it ends and span at most 366 days.",
    ),
    TRANSACTION_IDEMPOTENCY_MISMATCH(
        HttpStatus.UNPROCESSABLE_CONTENT,
        "Idempotency key was already used with a different request.",
    ),
    ;

    override val code: String get() = name
}
