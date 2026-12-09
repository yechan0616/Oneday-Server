package app.yechan.oneday.domain.home.service

import app.yechan.oneday.domain.budget.dto.SuggestionStatus
import app.yechan.oneday.domain.budget.service.BudgetSuggestions
import app.yechan.oneday.domain.budget.service.Budgets
import app.yechan.oneday.domain.home.dto.HomeResponse
import app.yechan.oneday.domain.transaction.service.TransactionSummaries
import app.yechan.oneday.domain.transaction.service.Transactions
import app.yechan.oneday.global.common.time.seoulRange
import app.yechan.oneday.global.common.time.todayInSeoul
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.time.YearMonth
import java.util.UUID

@Service
class Home(
    private val transactions: Transactions,
    private val summaries: TransactionSummaries,
    private val budgets: Budgets,
    private val suggestions: BudgetSuggestions,
    private val clock: Clock,
) {
    @Transactional(readOnly = true)
    fun of(userId: UUID): HomeResponse {
        val today = clock.todayInSeoul()
        val month = YearMonth.from(today)
        val todayTotals = summaries.totals(userId, today.seoulRange())
        val latest = transactions.list(userId, today, today, null, null, 0, TODAY_LIMIT)
        val monthTotals = summaries.totals(userId, month.seoulRange())
        val budget = budgets.get(userId, month)
        val suggestion = suggestions.suggest(userId, month)
        return HomeResponse(
            date = today,
            today =
                HomeResponse.Today(
                    expense = todayTotals.expense,
                    count = todayTotals.expenseCount,
                    transactions = latest.items,
                    hasMore = latest.totalItems > latest.items.size,
                ),
            month = HomeResponse.Month(month, monthTotals.income, monthTotals.expense),
            budget =
                budget.amount?.let { amount ->
                    HomeResponse.Budget(
                        amount,
                        budget.spent,
                        amount - budget.spent,
                        checkNotNull(budget.progressPercent),
                    )
                },
            suggestion =
                suggestion.amount
                    ?.takeIf { suggestion.status == SuggestionStatus.AVAILABLE }
                    ?.let { HomeResponse.Suggestion(suggestion.status, it) },
        )
    }

    private companion object {
        const val TODAY_LIMIT = 5
    }
}
