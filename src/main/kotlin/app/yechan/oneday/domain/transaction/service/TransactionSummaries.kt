package app.yechan.oneday.domain.transaction.service

import app.yechan.oneday.domain.category.dto.CategoryType
import app.yechan.oneday.domain.category.service.Categories
import app.yechan.oneday.domain.transaction.dto.CategoryTotal
import app.yechan.oneday.domain.transaction.dto.DailyTotal
import app.yechan.oneday.domain.transaction.dto.MonthlyTotal
import app.yechan.oneday.domain.transaction.dto.TransactionCategory
import app.yechan.oneday.domain.transaction.dto.TypeTotals
import app.yechan.oneday.domain.transaction.repository.TransactionTotals
import app.yechan.oneday.global.common.time.seoulRange
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Instant
import java.time.YearMonth
import java.util.UUID

@Service
class TransactionSummaries(
    private val totals: TransactionTotals,
    private val categories: Categories,
) {
    @Transactional(readOnly = true)
    fun totals(
        userId: UUID,
        range: OpenEndRange<Instant>,
    ): TypeTotals {
        val byType = totals.byType(userId, range)
        val income = byType[CategoryType.INCOME]
        val expense = byType[CategoryType.EXPENSE]
        return TypeTotals(income?.amount ?: 0, expense?.amount ?: 0, income?.count ?: 0, expense?.count ?: 0)
    }

    @Transactional(readOnly = true)
    fun daily(
        userId: UUID,
        month: YearMonth,
    ): List<DailyTotal> {
        val rows = totals.byDay(userId, month.seoulRange()).groupBy { it.key }
        return (1..month.lengthOfMonth()).map { day ->
            val date = month.atDay(day)
            val found = rows[date].orEmpty()
            DailyTotal(date, found.sumOf(CategoryType.INCOME), found.sumOf(CategoryType.EXPENSE))
        }
    }

    @Transactional(readOnly = true)
    fun monthly(
        userId: UUID,
        from: YearMonth,
        toInclusive: YearMonth,
    ): List<MonthlyTotal> {
        val range = seoulRange(from.atDay(1), toInclusive.atEndOfMonth())
        val rows = totals.byMonth(userId, range).groupBy { YearMonth.from(it.key) }
        return generateSequence(from) { it.plusMonths(1) }
            .takeWhile { it <= toInclusive }
            .map { month ->
                val found = rows[month].orEmpty()
                MonthlyTotal(month, found.sumOf(CategoryType.INCOME), found.sumOf(CategoryType.EXPENSE))
            }.toList()
    }

    @Transactional(readOnly = true)
    fun expenseByCategory(
        userId: UUID,
        range: OpenEndRange<Instant>,
    ): List<CategoryTotal> {
        val rows = totals.byCategory(userId, range, CategoryType.EXPENSE)
        val byId = categories.find(userId, rows.map { it.first })
        return rows.map { (id, amount) -> CategoryTotal(TransactionCategory.of(checkNotNull(byId[id])), amount) }
    }

    private fun List<TransactionTotals.Row<*>>.sumOf(type: CategoryType): Long =
        filter { it.type == type }.sumOf { it.amount }
}
