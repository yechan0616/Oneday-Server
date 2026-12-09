package app.yechan.oneday.domain.budget.entity

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode

// Average of the recent months that had spending, rounded to the nearest 10,000 won.
class SuggestedBudget private constructor(
    val amount: Long?,
    val monthsUsed: Int,
) {
    companion object {
        const val MIN_MONTHS = 2
        private const val UNIT_SCALE = -4

        fun from(monthlyExpenses: List<Long>): SuggestedBudget {
            val spent = monthlyExpenses.filter { it > 0 }
            if (spent.size < MIN_MONTHS) return SuggestedBudget(null, spent.size)
            // Round once from the exact average; rounding to won first would turn 14,999.5 into 20,000.
            val average =
                BigDecimal
                    .valueOf(
                        spent.sum(),
                    ).divide(BigDecimal.valueOf(spent.size.toLong()), MathContext.DECIMAL64)
            val rounded = average.setScale(UNIT_SCALE, RoundingMode.HALF_UP).toLong()
            return SuggestedBudget(rounded.takeIf { it > 0 }, spent.size)
        }
    }
}
