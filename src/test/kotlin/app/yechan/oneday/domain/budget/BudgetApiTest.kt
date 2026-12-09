package app.yechan.oneday.domain.budget

import app.yechan.oneday.support.IntegrationTest
import app.yechan.oneday.support.asUser
import org.junit.jupiter.api.Test
import org.springframework.http.MediaType
import org.springframework.test.web.servlet.delete
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.put
import java.time.Instant
import java.util.UUID
import kotlin.test.assertEquals

class BudgetApiTest : IntegrationTest() {
    @Test
    fun `예산이 없으면 금액, 남은 금액, 진행률이 null이고 지출은 준다`() {
        val userId = createUser()
        createTransaction(userId, createCategory(userId), 412_000, DEFAULT_NOW)

        get(userId, "2026-12").andExpect {
            status { isOk() }
            jsonPath("$.month") { value("2026-12") }
            jsonPath("$.amount") { value(null) }
            jsonPath("$.spent") { value(412_000) }
            jsonPath("$.remaining") { value(null) }
            jsonPath("$.progressPercent") { value(null) }
        }
    }

    @Test
    fun `예산을 정하면 서울 기준 그 달 지출로 진행률을 내림해 준다`() {
        val userId = createUser()
        val food = createCategory(userId)
        createTransaction(userId, food, 412_000, DEFAULT_NOW)
        createTransaction(userId, food, 99_999, Instant.parse("2026-11-30T14:59:59Z"))
        createTransaction(userId, createCategory(userId, type = "INCOME"), 3_000_000, DEFAULT_NOW)

        set(userId, "2026-12", 800_000).andExpect {
            status { isOk() }
            jsonPath("$.amount") { value(800_000) }
            jsonPath("$.spent") { value(412_000) }
            jsonPath("$.remaining") { value(388_000) }
            jsonPath("$.progressPercent") { value(51) }
        }
    }

    @Test
    fun `예산을 넘으면 남은 금액은 음수, 진행률은 100을 넘는다`() {
        val userId = createUser()
        createTransaction(userId, createCategory(userId), 150_000, DEFAULT_NOW)

        set(userId, "2026-12", 100_000).andExpect {
            jsonPath("$.remaining") { value(-50_000) }
            jsonPath("$.progressPercent") { value(150) }
        }
    }

    @Test
    fun `다시 정하면 바꾸고 지우면 없어진다`() {
        val userId = createUser()
        set(userId, "2026-12", 800_000)

        set(userId, "2026-12", 600_000).andExpect { jsonPath("$.amount") { value(600_000) } }
        assertEquals(1, jdbc.queryForObject("select count(*) from budget", Int::class.java))

        repeat(2) {
            mockMvc.delete("/api/v1/budgets/2026-12") { with(asUser(userId)) }.andExpect { status { isNoContent() } }
        }
        get(userId, "2026-12").andExpect { jsonPath("$.amount") { value(null) } }
    }

    @Test
    fun `금액과 월이 잘못되면 INVALID_INPUT`() {
        val userId = createUser()

        listOf(0L, 1_000_000_001L).forEach { amount ->
            set(userId, "2026-12", amount).andExpect {
                status { isBadRequest() }
                jsonPath("$.code") { value("INVALID_INPUT") }
            }
        }
        listOf("2026-13", "2026-12-01", "1999-12", "2101-01").forEach { month ->
            get(userId, month).andExpect {
                status { isBadRequest() }
                jsonPath("$.code") { value("INVALID_INPUT") }
            }
        }
    }

    @Test
    fun `다른 사용자의 예산과 지출은 보이지 않는다`() {
        val owner = createUser()
        createTransaction(owner, createCategory(owner), 50_000, DEFAULT_NOW)
        set(owner, "2026-12", 800_000)

        get(createUser(), "2026-12").andExpect {
            jsonPath("$.amount") { value(null) }
            jsonPath("$.spent") { value(0) }
        }
    }

    @Test
    fun `토큰 없이 예산 경로는 401`() {
        mockMvc.get("/api/v1/budgets/2026-12").andExpect { status { isUnauthorized() } }
    }

    private fun get(
        userId: UUID,
        month: String,
    ) = mockMvc.get("/api/v1/budgets/$month") { with(asUser(userId)) }

    private fun set(
        userId: UUID,
        month: String,
        amount: Long,
    ) = mockMvc.put("/api/v1/budgets/$month") {
        with(asUser(userId))
        contentType = MediaType.APPLICATION_JSON
        content = """{"amount":$amount}"""
    }
}
