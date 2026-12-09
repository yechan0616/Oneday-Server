package app.yechan.oneday.domain.budget.service

import app.yechan.oneday.domain.budget.dto.BudgetResponse
import app.yechan.oneday.domain.budget.dto.BudgetSuggestionResponse
import app.yechan.oneday.domain.budget.dto.SuggestionStatus
import app.yechan.oneday.domain.budget.entity.SuggestedBudget
import app.yechan.oneday.domain.budget.exception.BudgetErrorCode
import app.yechan.oneday.domain.budget.repository.BudgetSuggestionDismissals
import app.yechan.oneday.domain.transaction.service.TransactionSummaries
import app.yechan.oneday.global.error.BusinessException
import org.hibernate.id.uuid.UuidVersion7Strategy
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.time.YearMonth
import java.util.UUID

@Service
class BudgetSuggestions(
    private val budgets: Budgets,
    private val dismissals: BudgetSuggestionDismissals,
    private val summaries: TransactionSummaries,
    private val clock: Clock,
) {
    // Read-only on purpose: the original saved suggestion state on every GET.
    @Transactional(readOnly = true)
    fun suggest(
        userId: UUID,
        month: YearMonth,
    ): BudgetSuggestionResponse {
        Budgets.requireSupported(month)
        val previous = summaries.monthly(userId, month.minusMonths(LOOKBACK_MONTHS), month.minusMonths(1))
        val suggested = SuggestedBudget.from(previous.map { it.expense })
        val status =
            when {
                budgets.exists(userId, month) -> SuggestionStatus.BUDGET_EXISTS
                dismissals.isDismissed(userId, month.atDay(1)) -> SuggestionStatus.DISMISSED
                suggested.amount == null -> SuggestionStatus.NOT_ENOUGH_DATA
                else -> SuggestionStatus.AVAILABLE
            }
        val amount = suggested.amount.takeIf { status == SuggestionStatus.AVAILABLE }
        return BudgetSuggestionResponse(month, status, amount, suggested.monthsUsed)
    }

    @Transactional
    fun accept(
        userId: UUID,
        month: YearMonth,
    ): BudgetResponse {
        val suggestion = suggest(userId, month)
        val amount =
            suggestion.amount?.takeIf { suggestion.status == SuggestionStatus.AVAILABLE }
                ?: throw BusinessException(BudgetErrorCode.BUDGET_SUGGESTION_UNAVAILABLE)
        return budgets.set(userId, month, amount)
    }

    @Transactional
    fun dismiss(
        userId: UUID,
        month: YearMonth,
    ) {
        Budgets.requireSupported(month)
        dismissals.dismiss(UuidVersion7Strategy.INSTANCE.generateUuid(null), userId, month.atDay(1), clock.instant())
    }

    private companion object {
        const val LOOKBACK_MONTHS = 3L
    }
}
