package app.yechan.oneday.domain.budget.dto

import com.fasterxml.jackson.annotation.JsonValue
import jakarta.validation.constraints.Max
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.NotNull
import java.time.YearMonth

data class SetBudgetRequest(
    @field:NotNull @field:Min(1) @field:Max(1_000_000_000) val amount: Long?,
)

data class BudgetResponse(
    val month: YearMonth,
    val amount: Long?,
    val spent: Long,
    val remaining: Long?,
    val progressPercent: Int?,
)

data class BudgetSuggestionResponse(
    val month: YearMonth,
    val status: SuggestionStatus,
    val amount: Long?,
    val monthsUsed: Int,
)

enum class SuggestionStatus {
    AVAILABLE,
    BUDGET_EXISTS,
    DISMISSED,
    NOT_ENOUGH_DATA,
    ;

    @JsonValue
    fun json(): String = name.lowercase()
}
