package app.yechan.oneday.domain.transaction

import app.yechan.oneday.domain.transaction.dto.DailyTotal
import app.yechan.oneday.domain.transaction.dto.MonthlyTotal
import app.yechan.oneday.domain.transaction.dto.TypeTotals
import app.yechan.oneday.domain.transaction.service.TransactionSummaries
import app.yechan.oneday.global.common.time.seoulRange
import app.yechan.oneday.support.IntegrationTest
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import kotlin.test.assertEquals

class TransactionSummariesTest : IntegrationTest() {
    @Autowired
    private lateinit var summaries: TransactionSummaries

    @Test
    fun `월 합계는 서울 기준 그 달의 수입과 지출이다`() {
        val userId = createUser()
        val food = createCategory(userId)
        val salary = createCategory(userId, type = "INCOME")
        createTransaction(userId, food, 1_000, Instant.parse("2026-11-30T14:59:59Z"))
        createTransaction(userId, food, 2_000, Instant.parse("2026-11-30T15:00:00Z"))
        createTransaction(userId, food, 3_000, Instant.parse("2026-12-31T14:59:59Z"))
        createTransaction(userId, food, 4_000, Instant.parse("2026-12-31T15:00:00Z"))
        createTransaction(userId, salary, 50_000, DEFAULT_NOW)
        createTransaction(createUser(), createCategory(createUser()), 9_999, DEFAULT_NOW)

        assertEquals(
            TypeTotals(income = 50_000, expense = 5_000, incomeCount = 1, expenseCount = 2),
            summaries.totals(userId, YearMonth.of(2026, 12).seoulRange()),
        )
        assertEquals(TypeTotals(0, 0), summaries.totals(userId, YearMonth.of(2027, 2).seoulRange()))
    }

    @Test
    fun `일별 합계는 그 달 모든 날짜를 주고 서울 자정에 날짜가 바뀐다`() {
        val userId = createUser()
        val food = createCategory(userId)
        val salary = createCategory(userId, type = "INCOME")
        createTransaction(userId, food, 1_000, Instant.parse("2026-02-01T14:59:59Z"))
        createTransaction(userId, food, 2_000, Instant.parse("2026-02-01T15:00:00Z"))
        createTransaction(userId, salary, 7_000, Instant.parse("2026-02-02T03:00:00Z"))

        val daily = summaries.daily(userId, YearMonth.of(2026, 2))

        assertEquals(28, daily.size)
        assertEquals(DailyTotal(LocalDate.of(2026, 2, 1), 0, 1_000), daily[0])
        assertEquals(DailyTotal(LocalDate.of(2026, 2, 2), 7_000, 2_000), daily[1])
        assertEquals(DailyTotal(LocalDate.of(2026, 2, 28), 0, 0), daily.last())
    }

    @Test
    fun `월별 합계는 빈 달도 0으로 채운다`() {
        val userId = createUser()
        val food = createCategory(userId)
        createTransaction(userId, food, 1_000, Instant.parse("2026-09-30T15:00:00Z"))
        createTransaction(userId, food, 2_000, Instant.parse("2026-12-01T00:00:00Z"))
        createTransaction(userId, food, 9_000, Instant.parse("2026-12-31T15:00:00Z"))

        assertEquals(
            listOf(
                MonthlyTotal(YearMonth.of(2026, 10), 0, 1_000),
                MonthlyTotal(YearMonth.of(2026, 11), 0, 0),
                MonthlyTotal(YearMonth.of(2026, 12), 0, 2_000),
            ),
            summaries.monthly(userId, YearMonth.of(2026, 10), YearMonth.of(2026, 12)),
        )
    }

    @Test
    fun `카테고리별 지출은 금액 큰 순이고 수입은 빠진다`() {
        val userId = createUser()
        val food = createCategory(userId, key = "food", name = null)
        val coffee = createCategory(userId, name = "Coffee")
        val salary = createCategory(userId, type = "INCOME")
        createTransaction(userId, coffee, 4_000, DEFAULT_NOW)
        createTransaction(userId, food, 3_000, DEFAULT_NOW)
        createTransaction(userId, food, 2_000, DEFAULT_NOW)
        createTransaction(userId, salary, 100_000, DEFAULT_NOW)

        val totals =
            summaries.expenseByCategory(
                userId,
                seoulRange(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31)),
            )

        assertEquals(listOf(food to 5_000L, coffee to 4_000L), totals.map { it.category.id to it.amount })
        assertEquals("food", totals[0].category.key)
    }
}
