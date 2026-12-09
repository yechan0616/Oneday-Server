package app.yechan.oneday.domain.subscription

import app.yechan.oneday.domain.subscription.service.SubscriptionBilling
import app.yechan.oneday.support.IntegrationTest
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import java.time.Instant
import java.time.LocalDate
import java.util.UUID
import kotlin.test.assertEquals

class SubscriptionBillingTest : IntegrationTest() {
    @Autowired
    private lateinit var billing: SubscriptionBilling

    @Test
    fun `서버가 꺼져 있던 동안의 결제를 다음 실행에서 모두 만든다`() {
        val userId = createUser()
        val id =
            createSubscription(userId, createCategory(userId), billingDay = 9, startDate = LocalDate.of(2026, 1, 9))
        createPayment(id, LocalDate.of(2026, 9, 9))

        assertEquals(3, billing.fillAll())

        assertEquals(dates("2026-09-09", "2026-10-09", "2026-11-09", "2026-12-09"), billingDates(id))
    }

    @Test
    fun `여러 번 돌아도 결과가 같다`() {
        val userId = createUser()
        val id = createSubscription(userId, createCategory(userId), startDate = LocalDate.of(2026, 10, 9))

        assertEquals(3, billing.fillAll())
        assertEquals(0, billing.fillAll())

        assertEquals(dates("2026-10-09", "2026-11-09", "2026-12-09"), billingDates(id))
    }

    @Test
    fun `오늘 결제일이 아직 안 됐으면 만들지 않고 날짜가 바뀌면 만든다`() {
        val userId = createUser()
        val id =
            createSubscription(userId, createCategory(userId), billingDay = 10, startDate = LocalDate.of(2026, 12, 1))

        billing.fillAll()
        assertEquals(emptyList(), billingDates(id))

        clock.set(Instant.parse("2026-12-09T15:00:00Z"))
        billing.fillAll()
        assertEquals(dates("2026-12-10"), billingDates(id))
    }

    @Test
    fun `자동 결제 구독은 결제일 09시 KST의 거래를 만든다`() {
        val userId = createUser()
        val category = createCategory(userId)
        val id =
            createSubscription(
                userId,
                category,
                name = "iCloud+",
                amount = 4_400,
                startDate = LocalDate.of(2026, 12, 9),
                autoPay = true,
            )

        billing.fillAll()

        val row = jdbc.queryForMap("select category_id, type, amount, occurred_at, title from transaction")
        assertEquals(category, row["category_id"])
        assertEquals("EXPENSE", row["type"])
        assertEquals(4_400L, row["amount"])
        assertEquals(Instant.parse("2026-12-09T00:00:00Z"), (row["occurred_at"] as java.sql.Timestamp).toInstant())
        assertEquals("iCloud+", row["title"])
        assertEquals(
            jdbc.queryForObject("select id from transaction", UUID::class.java),
            jdbc.queryForObject(
                "select transaction_id from subscription_payment where subscription_id = ?",
                UUID::class.java,
                id,
            ),
        )
    }

    @Test
    fun `꺼진 구독은 결제를 만들지 않는다`() {
        val userId = createUser()
        createSubscription(userId, createCategory(userId), active = false)

        assertEquals(0, billing.fillAll())
    }

    @Test
    fun `한 번에 구독당 최근 24건까지만 만든다`() {
        val userId = createUser()
        val id =
            createSubscription(userId, createCategory(userId), billingDay = 1, startDate = LocalDate.of(2020, 1, 1))

        assertEquals(24, billing.fillAll())

        val created = billingDates(id)
        assertEquals(LocalDate.of(2025, 1, 1), created.first())
        assertEquals(LocalDate.of(2026, 12, 1), created.last())
    }

    private fun billingDates(subscriptionId: UUID): List<LocalDate> =
        jdbc
            .queryForList(
                "select billing_date from subscription_payment where subscription_id = ? order by billing_date",
                LocalDate::class.java,
                subscriptionId,
            ).filterNotNull()

    private fun dates(vararg values: String) = values.map(LocalDate::parse)
}
