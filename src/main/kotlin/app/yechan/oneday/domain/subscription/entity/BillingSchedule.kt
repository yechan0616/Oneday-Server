package app.yechan.oneday.domain.subscription.entity

import app.yechan.oneday.domain.subscription.dto.BillingCycle
import java.time.LocalDate
import java.time.Year
import java.time.YearMonth

class BillingSchedule(
    private val cycle: BillingCycle,
    private val billingDay: Int,
    private val startDate: LocalDate,
) {
    init {
        require(billingDay in 1..31) { "Billing day must be between 1 and 31" }
    }

    fun datesBetween(
        from: LocalDate,
        toInclusive: LocalDate,
    ): List<LocalDate> {
        val first = maxOf(from, startDate)
        if (first > toInclusive) return emptyList()
        return generateSequence(firstPeriod(first)) { next(it) }
            .map(::dateIn)
            .dropWhile { it < first }
            .takeWhile { it <= toInclusive }
            .toList()
    }

    fun nextOnOrAfter(date: LocalDate): LocalDate {
        val first = maxOf(date, startDate)
        return generateSequence(firstPeriod(first)) { next(it) }.map(::dateIn).first { it >= first }
    }

    private fun firstPeriod(date: LocalDate): YearMonth =
        when (cycle) {
            BillingCycle.MONTHLY -> YearMonth.from(date)
            BillingCycle.YEARLY -> Year.of(date.year).atMonth(startDate.month)
        }

    private fun next(period: YearMonth): YearMonth =
        when (cycle) {
            BillingCycle.MONTHLY -> period.plusMonths(1)
            BillingCycle.YEARLY -> period.plusYears(1)
        }

    // Months without the billing day (31st, February) bill on their last day.
    private fun dateIn(period: YearMonth): LocalDate = period.atDay(minOf(billingDay, period.lengthOfMonth()))
}
