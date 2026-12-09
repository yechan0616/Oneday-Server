package app.yechan.oneday.domain.home.dto

import app.yechan.oneday.domain.budget.dto.SuggestionStatus
import app.yechan.oneday.domain.transaction.dto.TransactionResponse
import java.time.LocalDate
import java.time.YearMonth

data class HomeResponse(
    val date: LocalDate,
    val today: Today,
    val month: Month,
    val budget: Budget?,
    val suggestion: Suggestion?,
) {
    data class Today(
        val expense: Long,
        val count: Int,
        val transactions: List<TransactionResponse>,
        val hasMore: Boolean,
    )

    data class Month(
        val month: YearMonth,
        val income: Long,
        val expense: Long,
    )

    data class Budget(
        val amount: Long,
        val spent: Long,
        val remaining: Long,
        val progressPercent: Int,
    )

    data class Suggestion(
        val status: SuggestionStatus,
        val amount: Long,
    )
}
