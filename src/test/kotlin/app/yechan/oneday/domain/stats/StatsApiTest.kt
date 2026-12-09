package app.yechan.oneday.domain.stats

import app.yechan.oneday.support.IntegrationTest
import app.yechan.oneday.support.asUser
import org.hamcrest.Matchers.contains
import org.hamcrest.Matchers.hasSize
import org.junit.jupiter.api.Test
import org.springframework.test.web.servlet.get
import java.time.Instant
import java.util.UUID

class StatsApiTest : IntegrationTest() {
    @Test
    fun `월 통계는 수입, 지출, 잔액과 카테고리별 지출 비율, 모든 날짜의 일별 합계를 준다`() {
        val userId = createUser()
        val food = createCategory(userId, key = "food", name = null)
        val coffee = createCategory(userId, name = "Coffee")
        val salary = createCategory(userId, type = "INCOME")
        createTransaction(userId, food, 20_000, Instant.parse("2026-12-01T03:00:00Z"))
        createTransaction(userId, food, 10_000, Instant.parse("2026-12-09T03:00:00Z"))
        createTransaction(userId, coffee, 15_000, Instant.parse("2026-12-09T05:00:00Z"))
        createTransaction(userId, salary, 3_000_000, Instant.parse("2026-12-09T01:00:00Z"))
        createTransaction(userId, food, 99_999, Instant.parse("2026-11-30T14:59:59Z"))

        month(userId, "2026-12").andExpect {
            status { isOk() }
            jsonPath("$.month") { value("2026-12") }
            jsonPath("$.income") { value(3_000_000) }
            jsonPath("$.expense") { value(45_000) }
            jsonPath("$.balance") { value(2_955_000) }
            jsonPath("$.byCategory[*].category.id") { value(contains(food.toString(), coffee.toString())) }
            jsonPath("$.byCategory[0].category.key") { value("food") }
            jsonPath("$.byCategory[*].amount") { value(contains(30_000, 15_000)) }
            jsonPath("$.byCategory[*].percent") { value(contains(66, 33)) }
            jsonPath("$.daily", hasSize<Any>(31))
            jsonPath("$.daily[0].date") { value("2026-12-01") }
            jsonPath("$.daily[0].expense") { value(20_000) }
            jsonPath("$.daily[8].income") { value(3_000_000) }
            jsonPath("$.daily[8].expense") { value(25_000) }
            jsonPath("$.daily[30].expense") { value(0) }
        }
    }

    @Test
    fun `거래가 없는 달은 0과 빈 카테고리 목록을 준다`() {
        val userId = createUser()

        month(userId, "2027-02").andExpect {
            jsonPath("$.expense") { value(0) }
            jsonPath("$.balance") { value(0) }
            jsonPath("$.byCategory", hasSize<Any>(0))
            jsonPath("$.daily", hasSize<Any>(28))
        }
    }

    @Test
    fun `연 통계는 12개월 합계를 서울 기준으로 준다`() {
        val userId = createUser()
        val food = createCategory(userId)
        val salary = createCategory(userId, type = "INCOME")
        createTransaction(userId, food, 1_000, Instant.parse("2025-12-31T15:00:00Z"))
        createTransaction(userId, food, 2_000, Instant.parse("2026-06-15T03:00:00Z"))
        createTransaction(userId, salary, 50_000, Instant.parse("2026-12-31T14:59:59Z"))
        createTransaction(userId, food, 9_000, Instant.parse("2026-12-31T15:00:00Z"))

        year(userId, "2026").andExpect {
            status { isOk() }
            jsonPath("$.year") { value(2026) }
            jsonPath("$.income") { value(50_000) }
            jsonPath("$.expense") { value(3_000) }
            jsonPath("$.balance") { value(47_000) }
            jsonPath("$.months", hasSize<Any>(12))
            jsonPath("$.months[0].month") { value("2026-01") }
            jsonPath("$.months[0].expense") { value(1_000) }
            jsonPath("$.months[5].expense") { value(2_000) }
            jsonPath("$.months[11].income") { value(50_000) }
            jsonPath("$.months[11].expense") { value(0) }
        }
    }

    @Test
    fun `다른 사용자의 거래는 통계에 들어가지 않는다`() {
        val owner = createUser()
        createTransaction(owner, createCategory(owner), 10_000, DEFAULT_NOW)
        val stranger = createUser()

        month(stranger, "2026-12").andExpect { jsonPath("$.expense") { value(0) } }
        year(stranger, "2026").andExpect { jsonPath("$.expense") { value(0) } }
    }

    @Test
    fun `월과 연도 형식이나 범위가 틀리면 INVALID_INPUT`() {
        val userId = createUser()

        listOf("2026-13", "1999-12", "2101-01").forEach { value ->
            month(userId, value).andExpect {
                status { isBadRequest() }
                jsonPath("$.code") { value("INVALID_INPUT") }
            }
        }
        listOf("1999", "2101", "abc").forEach { value ->
            year(userId, value).andExpect {
                status { isBadRequest() }
                jsonPath("$.code") { value("INVALID_INPUT") }
            }
        }
    }

    @Test
    fun `토큰 없이 통계 경로는 401`() {
        mockMvc.get("/api/v1/stats/months/2026-12").andExpect { status { isUnauthorized() } }
    }

    private fun month(
        userId: UUID,
        month: String,
    ) = mockMvc.get("/api/v1/stats/months/$month") { with(asUser(userId)) }

    private fun year(
        userId: UUID,
        year: String,
    ) = mockMvc.get("/api/v1/stats/years/$year") { with(asUser(userId)) }
}
