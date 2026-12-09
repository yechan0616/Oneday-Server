package app.yechan.oneday.domain.stats.service

import app.yechan.oneday.domain.stats.dto.CategoryShare
import app.yechan.oneday.domain.stats.dto.MonthStatsResponse
import app.yechan.oneday.domain.stats.dto.YearStatsResponse
import app.yechan.oneday.domain.transaction.service.TransactionSummaries
import app.yechan.oneday.global.common.time.seoulRange
import app.yechan.oneday.global.error.BusinessException
import app.yechan.oneday.global.error.CommonErrorCode
import app.yechan.oneday.global.error.FieldViolation
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Month
import java.time.Year
import java.time.YearMonth
import java.util.UUID

@Service
class MonthStats(
    private val summaries: TransactionSummaries,
) {
    @Transactional(readOnly = true)
    fun of(
        userId: UUID,
        month: YearMonth,
    ): MonthStatsResponse {
        requireSupported(month.year, "month")
        val totals = summaries.totals(userId, month.seoulRange())
        // Percents are floored, so they may add up to less than 100.
        val shares =
            summaries.expenseByCategory(userId, month.seoulRange()).map {
                CategoryShare(it.category, it.amount, Math.floorDiv(it.amount * PERCENT, totals.expense).toInt())
            }
        return MonthStatsResponse(
            month = month,
            income = totals.income,
            expense = totals.expense,
            balance = totals.income - totals.expense,
            byCategory = shares,
            daily = summaries.daily(userId, month),
        )
    }

    private companion object {
        const val PERCENT = 100L
    }
}

@Service
class YearStats(
    private val summaries: TransactionSummaries,
) {
    @Transactional(readOnly = true)
    fun of(
        userId: UUID,
        year: Int,
    ): YearStatsResponse {
        requireSupported(year, "year")
        val months =
            summaries.monthly(
                userId,
                Year.of(year).atMonth(Month.JANUARY),
                Year.of(year).atMonth(Month.DECEMBER),
            )
        val income = months.sumOf { it.income }
        val expense = months.sumOf { it.expense }
        return YearStatsResponse(year, income, expense, income - expense, months)
    }
}

private val SUPPORTED_YEARS = 2000..2100

private fun requireSupported(
    year: Int,
    field: String,
) {
    if (year !in SUPPORTED_YEARS) {
        throw BusinessException(
            CommonErrorCode.INVALID_INPUT,
            violations = listOf(FieldViolation(field, "must be between 2000 and 2100")),
        )
    }
}
