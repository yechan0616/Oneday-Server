package app.yechan.oneday.domain.subscription.entity

import app.yechan.oneday.domain.subscription.dto.BillingCycle
import org.junit.jupiter.api.Test
import java.time.LocalDate
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class BillingScheduleTest {
    @Test
    fun `31일 결제 구독은 그 날이 없는 달의 마지막 날에 결제한다`() {
        val schedule = BillingSchedule(BillingCycle.MONTHLY, 31, LocalDate.of(2027, 1, 1))

        assertEquals(
            listOf(date(2027, 1, 31), date(2027, 2, 28), date(2027, 3, 31), date(2027, 4, 30)),
            schedule.datesBetween(date(2027, 1, 1), date(2027, 4, 30)),
        )
        assertEquals(listOf(date(2028, 2, 29)), schedule.datesBetween(date(2028, 2, 1), date(2028, 2, 29)))
    }

    @Test
    fun `시작일 이전 날짜는 결제일이 아니다`() {
        val schedule = BillingSchedule(BillingCycle.MONTHLY, 5, LocalDate.of(2026, 12, 9))

        assertEquals(listOf(date(2027, 1, 5)), schedule.datesBetween(date(2026, 11, 1), date(2027, 1, 31)))
        assertEquals(date(2027, 1, 5), schedule.nextOnOrAfter(date(2026, 1, 1)))
    }

    @Test
    fun `시작일이 결제일이면 그날부터 결제한다`() {
        val schedule = BillingSchedule(BillingCycle.MONTHLY, 9, LocalDate.of(2026, 12, 9))

        assertEquals(listOf(date(2026, 12, 9)), schedule.datesBetween(date(2026, 12, 9), date(2026, 12, 9)))
        assertEquals(date(2026, 12, 9), schedule.nextOnOrAfter(date(2026, 12, 9)))
        assertEquals(date(2027, 1, 9), schedule.nextOnOrAfter(date(2026, 12, 10)))
    }

    @Test
    fun `연간 구독은 시작한 달에만 결제한다`() {
        val schedule = BillingSchedule(BillingCycle.YEARLY, 29, LocalDate.of(2024, 2, 29))

        assertEquals(
            listOf(date(2024, 2, 29), date(2025, 2, 28), date(2026, 2, 28)),
            schedule.datesBetween(date(2024, 1, 1), date(2026, 12, 31)),
        )
        assertEquals(date(2027, 2, 28), schedule.nextOnOrAfter(date(2026, 3, 1)))
    }

    @Test
    fun `범위가 시작일보다 앞서 끝나면 비어 있다`() {
        val schedule = BillingSchedule(BillingCycle.MONTHLY, 1, LocalDate.of(2027, 1, 1))

        assertTrue(schedule.datesBetween(date(2026, 1, 1), date(2026, 12, 31)).isEmpty())
    }

    private fun date(
        year: Int,
        month: Int,
        day: Int,
    ) = LocalDate.of(year, month, day)
}
