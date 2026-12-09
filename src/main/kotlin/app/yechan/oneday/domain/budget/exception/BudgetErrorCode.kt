package app.yechan.oneday.domain.budget.exception

import app.yechan.oneday.global.error.ErrorCode
import org.springframework.http.HttpStatus

enum class BudgetErrorCode(
    override val status: HttpStatus,
    override val message: String,
) : ErrorCode {
    BUDGET_SUGGESTION_UNAVAILABLE(HttpStatus.CONFLICT, "There is no budget suggestion for this month."),
    ;

    override val code: String get() = name
}
