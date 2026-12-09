package app.yechan.oneday.domain.stats.dto

import app.yechan.oneday.domain.transaction.dto.DailyTotal
import app.yechan.oneday.domain.transaction.dto.MonthlyTotal
import app.yechan.oneday.domain.transaction.dto.TransactionCategory
import java.time.YearMonth

data class MonthStatsResponse(
    val month: YearMonth,
    val income: Long,
    val expense: Long,
    val balance: Long,
    val byCategory: List<CategoryShare>,
    val daily: List<DailyTotal>,
)

data class CategoryShare(
    val category: TransactionCategory,
    val amount: Long,
    val percent: Int,
)

data class YearStatsResponse(
    val year: Int,
    val income: Long,
    val expense: Long,
    val balance: Long,
    val months: List<MonthlyTotal>,
)
