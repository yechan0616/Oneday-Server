package app.yechan.oneday.domain.budget

import app.yechan.oneday.support.IntegrationTest
import app.yechan.oneday.support.asUser
import org.junit.jupiter.api.Test
import org.springframework.http.MediaType
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.post
import org.springframework.test.web.servlet.put
import java.time.Instant
import java.util.UUID
import kotlin.test.assertEquals

class BudgetSuggestionApiTest : IntegrationTest() {
    @Test
    fun `지난 3개월 중 지출이 있는 달이 1개면 not_enough_data`() {
        val userId = createUser()
        spend(userId, "2026-11-15T03:00:00Z", 500_000)

        suggestion(userId).andExpect {
            status { isOk() }
            jsonPath("$.month") { value("2026-12") }
            jsonPath("$.status") { value("not_enough_data") }
            jsonPath("$.amount") { value(null) }
            jsonPath("$.monthsUsed") { value(1) }
        }
    }

    @Test
    fun `지출이 있는 달이 2개 이상이면 그 평균을 1만 원 단위로 추천한다`() {
        val userId = createUser()
        spend(userId, "2026-10-15T03:00:00Z", 700_000)
        spend(userId, "2026-11-15T03:00:00Z", 794_999)
        spend(userId, "2026-08-15T03:00:00Z", 9_000_000)
        spend(userId, DEFAULT_NOW.toString(), 9_000_000)

        suggestion(userId).andExpect {
            jsonPath("$.status") { value("available") }
            jsonPath("$.amount") { value(750_000) }
            jsonPath("$.monthsUsed") { value(2) }
        }
    }

    @Test
    fun `달 경계는 서울 기준이다`() {
        val userId = createUser()
        spend(userId, "2026-09-30T15:00:00Z", 100_000)
        spend(userId, "2026-11-30T14:59:59Z", 100_000)

        suggestion(userId).andExpect {
            jsonPath("$.status") { value("available") }
            jsonPath("$.monthsUsed") { value(2) }
        }
    }

    @Test
    fun `예산이 있으면 budget_exists, 숨겼으면 dismissed이고 조회만으로는 저장하지 않는다`() {
        val userId = createUser()
        twoMonthsOfSpending(userId)

        mockMvc.post("/api/v1/budgets/2026-12/suggestion/dismiss") { with(asUser(userId)) }.andExpect {
            status { isNoContent() }
        }
        suggestion(userId).andExpect { jsonPath("$.status") { value("dismissed") } }
        setBudget(userId, 500_000)
        suggestion(userId).andExpect {
            jsonPath("$.status") { value("budget_exists") }
            jsonPath("$.amount") { value(null) }
        }

        suggestion(createUser())
        assertEquals(1, jdbc.queryForObject("select count(*) from budget_suggestion_dismissal", Int::class.java))
    }

    @Test
    fun `추천을 수락하면 서버가 다시 계산한 금액으로 예산을 정한다`() {
        val userId = createUser()
        twoMonthsOfSpending(userId)

        accept(userId).andExpect {
            status { isOk() }
            jsonPath("$.month") { value("2026-12") }
            jsonPath("$.amount") { value(750_000) }
        }
        accept(userId).andExpect {
            status { isConflict() }
            jsonPath("$.code") { value("BUDGET_SUGGESTION_UNAVAILABLE") }
        }
    }

    @Test
    fun `추천이 없거나 숨긴 달은 수락할 수 없다`() {
        val userId = createUser()

        accept(userId).andExpect {
            status { isConflict() }
            jsonPath("$.code") { value("BUDGET_SUGGESTION_UNAVAILABLE") }
        }
        twoMonthsOfSpending(userId)
        repeat(2) { mockMvc.post("/api/v1/budgets/2026-12/suggestion/dismiss") { with(asUser(userId)) } }
        accept(userId).andExpect { status { isConflict() } }
        assertEquals(0, jdbc.queryForObject("select count(*) from budget", Int::class.java))
    }

    private fun twoMonthsOfSpending(userId: UUID) {
        spend(userId, "2026-10-15T03:00:00Z", 700_000)
        spend(userId, "2026-11-15T03:00:00Z", 800_000)
    }

    private fun spend(
        userId: UUID,
        at: String,
        amount: Long,
    ) {
        createTransaction(userId, createCategory(userId), amount, Instant.parse(at))
    }

    private fun suggestion(userId: UUID) = mockMvc.get("/api/v1/budgets/2026-12/suggestion") { with(asUser(userId)) }

    private fun accept(userId: UUID) =
        mockMvc.post("/api/v1/budgets/2026-12/suggestion/accept") { with(asUser(userId)) }

    private fun setBudget(
        userId: UUID,
        amount: Long,
    ) = mockMvc.put("/api/v1/budgets/2026-12") {
        with(asUser(userId))
        contentType = MediaType.APPLICATION_JSON
        content = """{"amount":$amount}"""
    }
}
