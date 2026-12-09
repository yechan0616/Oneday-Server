package app.yechan.oneday.domain.subscription

import app.yechan.oneday.support.IntegrationTest
import app.yechan.oneday.support.asUser
import org.hamcrest.Matchers.contains
import org.junit.jupiter.api.Test
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.test.web.servlet.delete
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.post
import org.springframework.test.web.servlet.put
import java.time.LocalDate
import java.util.UUID
import kotlin.test.assertEquals

class SubscriptionApiTest : IntegrationTest() {
    @Test
    fun `구독을 만들면 다음 결제일과 카테고리를 주고 오늘까지의 결제를 만든다`() {
        val userId = createUser()
        val category = createCategory(userId, key = "subscriptions", name = null)

        val result =
            create(userId, body(category, name = " Netflix ", billingDay = 9, startDate = "2026-11-09")).andExpect {
                status { isCreated() }
                jsonPath("$.name") { value("Netflix") }
                jsonPath("$.cycle") { value("monthly") }
                jsonPath("$.category.key") { value("subscriptions") }
                jsonPath("$.nextBillingDate") { value("2026-12-09") }
            }

        val id = json.readTree(result.andReturn().response.contentAsString)["id"].asString()
        assertEquals("/api/v1/subscriptions/$id", result.andReturn().response.getHeader(HttpHeaders.LOCATION))
        assertEquals(
            listOf(LocalDate.of(2026, 11, 9), LocalDate.of(2026, 12, 9)),
            jdbc.queryForList(
                "select billing_date from subscription_payment order by billing_date",
                LocalDate::class.java,
            ),
        )
    }

    @Test
    fun `입력이 잘못되면 INVALID_INPUT`() {
        val userId = createUser()
        val category = createCategory(userId)

        listOf(
            body(category, billingDay = 0),
            body(category, billingDay = 32),
            body(category, amount = 0),
            body(category, name = " "),
            body(category, name = "\u0000"),
            body(category, name = "a".repeat(41)),
            body(category, startDate = "1999-12-31"),
            body(category, cycle = "weekly"),
            """{"categoryId":"$category","name":"Netflix"}""",
        ).forEach { json ->
            create(userId, json).andExpect {
                status { isBadRequest() }
                jsonPath("$.code") { value("INVALID_INPUT") }
            }
        }
    }

    @Test
    fun `수입 카테고리는 SUBSCRIPTION_CATEGORY_NOT_EXPENSE, 남의 카테고리는 CATEGORY_NOT_FOUND`() {
        val userId = createUser()

        create(userId, body(createCategory(userId, type = "INCOME"))).andExpect {
            status { isUnprocessableContent() }
            jsonPath("$.code") { value("SUBSCRIPTION_CATEGORY_NOT_EXPENSE") }
        }
        create(userId, body(createCategory(createUser()))).andExpect {
            status { isNotFound() }
            jsonPath("$.code") { value("CATEGORY_NOT_FOUND") }
        }
    }

    @Test
    fun `사용자당 100개를 넘으면 SUBSCRIPTION_LIMIT_REACHED`() {
        val userId = createUser()
        val category = createCategory(userId)
        repeat(100) { createSubscription(userId, category, name = "s$it") }

        create(userId, body(category)).andExpect {
            status { isConflict() }
            jsonPath("$.code") { value("SUBSCRIPTION_LIMIT_REACHED") }
        }
    }

    @Test
    fun `목록은 다음 결제일 순이고 꺼진 구독은 다음 결제일이 없어 맨 뒤다`() {
        val userId = createUser()
        val category = createCategory(userId)
        createSubscription(userId, category, name = "Paused", billingDay = 10, active = false)
        createSubscription(userId, category, name = "Later", billingDay = 20)
        createSubscription(userId, category, name = "Today", billingDay = 9)
        createSubscription(
            userId,
            category,
            name = "Yearly",
            cycle = "YEARLY",
            billingDay = 1,
            startDate = LocalDate.of(2026, 3, 1),
        )

        mockMvc.get("/api/v1/subscriptions") { with(asUser(userId)) }.andExpect {
            status { isOk() }
            jsonPath("$[*].name") { value(contains("Today", "Later", "Yearly", "Paused")) }
            jsonPath("$[2].nextBillingDate") { value("2027-03-01") }
            jsonPath("$[3].nextBillingDate") { value(null) }
        }
    }

    @Test
    fun `구독 금액을 바꿔도 이미 만든 결제 금액은 그대로다`() {
        val userId = createUser()
        val category = createCategory(userId)
        val id = createSubscription(userId, category, amount = 17_000)
        createPayment(id, LocalDate.of(2026, 12, 9), amount = 17_000)

        rewrite(userId, id, body(category, amount = 20_000)).andExpect {
            status { isOk() }
            jsonPath("$.amount") { value(20_000) }
        }
        assertEquals(17_000, jdbc.queryForObject("select amount from subscription_payment", Long::class.java))
    }

    @Test
    fun `꺼진 구독을 다시 켜면 그날을 기록하고 그 전 결제는 채우지 않는다`() {
        val userId = createUser()
        val category = createCategory(userId)
        val id =
            createSubscription(userId, category, billingDay = 1, startDate = LocalDate.of(2026, 1, 1), active = false)

        rewrite(userId, id, body(category, billingDay = 1, startDate = "2026-01-01", active = true)).andExpect {
            status { isOk() }
            jsonPath("$.nextBillingDate") { value("2027-01-01") }
        }
        assertEquals(
            LocalDate.of(2026, 12, 9),
            jdbc.queryForObject("select resumed_on from subscription", LocalDate::class.java),
        )
        assertEquals(0, jdbc.queryForObject("select count(*) from subscription_payment", Int::class.java))
    }

    @Test
    fun `구독을 지우면 결제는 지워지고 이미 만든 거래는 남는다`() {
        val userId = createUser()
        val category = createCategory(userId)
        val id = createSubscription(userId, category)
        val payment = createPayment(id, LocalDate.of(2026, 12, 9))
        mockMvc.post("/api/v1/subscription-payments/$payment/pay") { with(asUser(userId)) }

        mockMvc.delete("/api/v1/subscriptions/$id") { with(asUser(userId)) }.andExpect { status { isNoContent() } }

        assertEquals(0, jdbc.queryForObject("select count(*) from subscription_payment", Int::class.java))
        assertEquals(1, jdbc.queryForObject("select count(*) from transaction", Int::class.java))
    }

    @Test
    fun `구독이 쓰는 카테고리는 지울 수 없다`() {
        val userId = createUser()
        val category = createCategory(userId)
        createSubscription(userId, category)

        mockMvc.delete("/api/v1/categories/$category") { with(asUser(userId)) }.andExpect {
            status { isConflict() }
            jsonPath("$.code") { value("CATEGORY_IN_USE") }
        }
    }

    @Test
    fun `요약은 켜진 구독 수와 월 고정 지출, 그 달 결제 완료 수를 준다`() {
        val userId = createUser()
        val category = createCategory(userId)
        val netflix = createSubscription(userId, category, amount = 17_000)
        val youtube = createSubscription(userId, category, name = "YouTube", amount = 14_900, billingDay = 1)
        createSubscription(userId, category, name = "Yearly", amount = 119_000, cycle = "YEARLY", billingDay = 1)
        createSubscription(userId, category, name = "Paused", amount = 50_000, active = false)
        val paid = createPayment(netflix, LocalDate.of(2026, 12, 9))
        createPayment(youtube, LocalDate.of(2026, 12, 1), amount = 14_900)
        createPayment(youtube, LocalDate.of(2026, 11, 1), amount = 14_900)
        mockMvc.post("/api/v1/subscription-payments/$paid/pay") { with(asUser(userId)) }

        mockMvc.get("/api/v1/subscriptions/summary?month=2026-12") { with(asUser(userId)) }.andExpect {
            status { isOk() }
            jsonPath("$.month") { value("2026-12") }
            jsonPath("$.activeCount") { value(3) }
            jsonPath("$.monthlyCommitted") { value(17_000 + 14_900 + 9_916) }
            jsonPath("$.paidCount") { value(1) }
            jsonPath("$.unpaidCount") { value(1) }
        }
    }

    @Test
    fun `다른 사용자의 구독은 읽기, 수정, 삭제할 수 없다`() {
        val owner = createUser()
        val id = createSubscription(owner, createCategory(owner))
        val stranger = createUser()
        val strangerCategory = createCategory(stranger)

        listOf(
            mockMvc.get("/api/v1/subscriptions/$id") { with(asUser(stranger)) },
            rewrite(stranger, id, body(strangerCategory)),
            mockMvc.delete("/api/v1/subscriptions/$id") { with(asUser(stranger)) },
        ).forEach {
            it.andExpect {
                status { isNotFound() }
                jsonPath("$.code") { value("SUBSCRIPTION_NOT_FOUND") }
            }
        }
        mockMvc
            .get(
                "/api/v1/subscriptions",
            ) { with(asUser(stranger)) }
            .andExpect { jsonPath("$.length()") { value(0) } }
    }

    @Test
    fun `토큰 없이 구독 경로는 401`() {
        mockMvc.get("/api/v1/subscriptions").andExpect { status { isUnauthorized() } }
        mockMvc.get("/api/v1/subscription-payments?month=2026-12").andExpect { status { isUnauthorized() } }
    }

    private fun body(
        categoryId: UUID,
        name: String = "Netflix",
        amount: Long = 17_000,
        cycle: String = "monthly",
        billingDay: Int = 9,
        startDate: String = "2027-01-01",
        autoPay: Boolean = false,
        active: Boolean = true,
    ): String =
        json.writeValueAsString(
            mapOf(
                "categoryId" to categoryId,
                "name" to name,
                "amount" to amount,
                "cycle" to cycle,
                "billingDay" to billingDay,
                "startDate" to startDate,
                "autoPay" to autoPay,
                "active" to active,
            ),
        )

    private fun create(
        userId: UUID,
        body: String,
    ) = mockMvc.post("/api/v1/subscriptions") {
        with(asUser(userId))
        contentType = MediaType.APPLICATION_JSON
        content = body
    }

    private fun rewrite(
        userId: UUID,
        id: UUID,
        body: String,
    ) = mockMvc.put("/api/v1/subscriptions/$id") {
        with(asUser(userId))
        contentType = MediaType.APPLICATION_JSON
        content = body
    }
}
