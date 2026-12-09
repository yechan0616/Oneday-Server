package app.yechan.oneday.domain.subscription.exception

import app.yechan.oneday.global.error.ErrorCode
import org.springframework.http.HttpStatus

enum class SubscriptionErrorCode(
    override val status: HttpStatus,
    override val message: String,
) : ErrorCode {
    SUBSCRIPTION_NOT_FOUND(HttpStatus.NOT_FOUND, "Subscription was not found."),
    SUBSCRIPTION_CATEGORY_NOT_EXPENSE(HttpStatus.UNPROCESSABLE_CONTENT, "Subscriptions need an expense category."),
    SUBSCRIPTION_PAYMENT_NOT_FOUND(HttpStatus.NOT_FOUND, "Subscription payment was not found."),
    SUBSCRIPTION_LIMIT_REACHED(HttpStatus.CONFLICT, "Subscription limit reached."),
    ;

    override val code: String get() = name
}
