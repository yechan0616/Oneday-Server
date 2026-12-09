package app.yechan.oneday.domain.home

import app.yechan.oneday.support.IntegrationTest
import app.yechan.oneday.support.asUser
import org.hamcrest.Matchers.contains
import org.hamcrest.Matchers.hasSize
import org.junit.jupiter.api.Test
import org.springframework.test.web.servlet.get
import java.time.Instant
import java.util.UUID

class HomeApiTest : IntegrationTest() {
    @Test
    fun `오늘 지출 합계와 건수는 지출만, 목록은 오늘 거래를 최신순으로 준다`() {
        val userId = createUser()
        val food = createCategory(userId)
        val salary = createCategory(userId, type = "INCOME")
        createTransaction(userId, food, 5_500, Instant.parse("2026-12-08T23:00:00Z"), title = "Subway")
        createTransaction(userId, food, 4_800, Instant.parse("2026-12-09T00:30:00Z"), title = "Starbucks Korea")
        createTransaction(userId, food, 9_000, Instant.parse("2026-12-09T02:00:00Z"), title = "GS25")
        createTransaction(userId, salary, 3_000_000, Instant.parse("2026-12-09T01:00:00Z"), title = "Salary")
        createTransaction(userId, food, 1_000, Instant.parse("2026-12-08T14:59:59Z"), title = "Yesterday")

        home(userId).andExpect {
            status { isOk() }
            jsonPath("$.date") { value("2026-12-09") }
            jsonPath("$.today.expense") { value(19_300) }
            jsonPath("$.today.count") { value(3) }
            jsonPath("$.today.transactions[*].title") { value(contains("GS25", "Salary", "Starbucks Korea", "Subway")) }
            jsonPath("$.today.hasMore") { value(false) }
            jsonPath("$.month.month") { value("2026-12") }
            jsonPath("$.month.income") { value(3_000_000) }
            jsonPath("$.month.expense") { value(20_300) }
        }
    }

    @Test
    fun `오늘 거래가 5건을 넘으면 5건만 주고 hasMore가 true다`() {
        val userId = createUser()
        val food = createCategory(userId)
        repeat(6) { createTransaction(userId, food, 1_000, DEFAULT_NOW) }

        home(userId).andExpect {
            jsonPath("$.today.count") { value(6) }
            jsonPath("$.today.transactions", hasSize<Any>(5))
            jsonPath("$.today.hasMore") { value(true) }
        }
    }

    @Test
    fun `오늘은 서울 자정에 바뀐다`() {
        val userId = createUser()
        createTransaction(userId, createCategory(userId), 4_800, DEFAULT_NOW)

        clock.set(Instant.parse("2026-12-09T15:00:00Z"))

        home(userId).andExpect {
            jsonPath("$.date") { value("2026-12-10") }
            jsonPath("$.today.expense") { value(0) }
            jsonPath("$.today.count") { value(0) }
            jsonPath("$.today.transactions", hasSize<Any>(0))
            jsonPath("$.month.expense") { value(4_800) }
        }
    }

    @Test
    fun `예산이 있으면 예산 진행률을 주고 추천은 없다`() {
        val userId = createUser()
        val food = createCategory(userId)
        spendInPastMonths(userId, food)
        createTransaction(userId, food, 412_000, DEFAULT_NOW)
        budget(userId, 800_000)

        home(userId).andExpect {
            jsonPath("$.budget.amount") { value(800_000) }
            jsonPath("$.budget.spent") { value(412_000) }
            jsonPath("$.budget.remaining") { value(388_000) }
            jsonPath("$.budget.progressPercent") { value(51) }
            jsonPath("$.suggestion") { value(null) }
        }
    }

    @Test
    fun `예산이 없고 추천이 있으면 추천을 준다`() {
        val userId = createUser()
        spendInPastMonths(userId, createCategory(userId))

        home(userId).andExpect {
            jsonPath("$.budget") { value(null) }
            jsonPath("$.suggestion.status") { value("available") }
            jsonPath("$.suggestion.amount") { value(750_000) }
        }
    }

    @Test
    fun `거래가 없으면 0과 빈 목록, 예산·추천 null이고 다른 사용자 거래는 보이지 않는다`() {
        val owner = createUser()
        createTransaction(owner, createCategory(owner), 4_800, DEFAULT_NOW)

        home(createUser()).andExpect {
            jsonPath("$.today.expense") { value(0) }
            jsonPath("$.today.transactions", hasSize<Any>(0))
            jsonPath("$.month.expense") { value(0) }
            jsonPath("$.budget") { value(null) }
            jsonPath("$.suggestion") { value(null) }
        }
    }

    @Test
    fun `토큰 없이 홈은 401`() {
        mockMvc.get("/api/v1/home").andExpect { status { isUnauthorized() } }
    }

    private fun spendInPastMonths(
        userId: UUID,
        category: UUID,
    ) {
        createTransaction(userId, category, 700_000, Instant.parse("2026-10-15T03:00:00Z"))
        createTransaction(userId, category, 800_000, Instant.parse("2026-11-15T03:00:00Z"))
    }

    private fun budget(
        userId: UUID,
        amount: Long,
    ) {
        jdbc.update(
            "insert into budget (id, user_id, month, amount, created_at, updated_at) values (?, ?, '2026-12-01', ?, now(), now())",
            UUID.randomUUID(),
            userId,
            amount,
        )
    }

    private fun home(userId: UUID) = mockMvc.get("/api/v1/home") { with(asUser(userId)) }
}
