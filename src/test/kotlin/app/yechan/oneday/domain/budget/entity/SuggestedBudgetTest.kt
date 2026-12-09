package app.yechan.oneday.domain.budget.entity

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals

class SuggestedBudgetTest {
    @Test
    fun `지출이 있는 달이 2개 미만이면 추천하지 않는다`() {
        listOf(listOf(0L, 0L, 0L), listOf(0L, 500_000L, 0L)).forEach { months ->
            val suggested = SuggestedBudget.from(months)

            assertEquals(null, suggested.amount)
            assertEquals(months.count { it > 0 }, suggested.monthsUsed)
        }
    }

    @Test
    fun `지출이 있는 달만 평균 내고 1만 원 단위로 반올림한다`() {
        assertEquals(750_000L, SuggestedBudget.from(listOf(0L, 700_000L, 800_000L)).amount)
        assertEquals(2, SuggestedBudget.from(listOf(0L, 700_000L, 800_000L)).monthsUsed)
        assertEquals(620_000L, SuggestedBudget.from(listOf(600_000L, 620_000L, 640_000L)).amount)
    }

    @Test
    fun `반올림 경계는 5천 원이다`() {
        assertEquals(10_000L, SuggestedBudget.from(listOf(14_999L, 14_999L)).amount)
        assertEquals(20_000L, SuggestedBudget.from(listOf(15_000L, 15_000L)).amount)
        assertEquals(10_000L, SuggestedBudget.from(listOf(14_999L, 15_000L)).amount)
    }

    @Test
    fun `반올림해서 1만 원이 안 되면 추천하지 않는다`() {
        val suggested = SuggestedBudget.from(listOf(3_000L, 4_000L))

        assertEquals(null, suggested.amount)
        assertEquals(2, suggested.monthsUsed)
    }
}
