package app.yechan.oneday.domain.subscription

import app.yechan.oneday.support.IntegrationTest
import app.yechan.oneday.support.asUser
import org.hamcrest.Matchers.contains
import org.junit.jupiter.api.Test
import org.springframework.test.web.servlet.delete
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.post
import java.time.LocalDate
import java.util.UUID
import kotlin.test.assertEquals

class SubscriptionPaymentApiTest : IntegrationTest() {
    @Test
    fun `그 달 결제를 결제일 순으로 준다`() {
        val userId = createUser()
        val category = createCategory(userId)
        val netflix = createSubscription(userId, category, name = "Netflix")
        val youtube = createSubscription(userId, category, name = "YouTube Premium", amount = 14_900, billingDay = 1)
        createPayment(netflix, LocalDate.of(2026, 12, 9))
        createPayment(youtube, LocalDate.of(2026, 12, 1), amount = 14_900)
        createPayment(youtube, LocalDate.of(2026, 11, 1), amount = 14_900)

        mockMvc.get("/api/v1/subscription-payments?month=2026-12") { with(asUser(userId)) }.andExpect {
            status { isOk() }
            jsonPath("$[*].subscriptionName") { value(contains("YouTube Premium", "Netflix")) }
            jsonPath("$[0].billingDate") { value("2026-12-01") }
            jsonPath("$[0].amount") { value(14_900) }
            jsonPath("$[0].paid") { value(false) }
            jsonPath("$[0].transactionId") { value(null) }
        }
    }

    @Test
    fun `결제 완료하면 거래가 생기고 다시 완료해도 하나다`() {
        val userId = createUser()
        val payment = paymentFor(userId)

        val first =
            pay(userId, payment).andExpect {
                status { isOk() }
                jsonPath("$.paid") { value(true) }
                jsonPath("$.transactionId") { exists() }
            }
        val transactionId = json.readTree(first.andReturn().response.contentAsString)["transactionId"].asString()

        pay(userId, payment).andExpect { jsonPath("$.transactionId") { value(transactionId) } }
        assertEquals(1, jdbc.queryForObject("select count(*) from transaction", Int::class.java))
        mockMvc.get("/api/v1/transactions/$transactionId") { with(asUser(userId)) }.andExpect {
            jsonPath("$.subscriptionPaymentId") { value(payment.toString()) }
            jsonPath("$.title") { value("Netflix") }
        }
    }

    @Test
    fun `완료를 취소하면 거래가 지워진다`() {
        val userId = createUser()
        val payment = paymentFor(userId)
        pay(userId, payment)

        mockMvc.delete("/api/v1/subscription-payments/$payment/pay") { with(asUser(userId)) }.andExpect {
            status { isNoContent() }
        }
        mockMvc.delete("/api/v1/subscription-payments/$payment/pay") { with(asUser(userId)) }.andExpect {
            status { isNoContent() }
        }

        assertEquals(0, jdbc.queryForObject("select count(*) from transaction", Int::class.java))
        assertEquals(null, jdbc.queryForObject("select transaction_id from subscription_payment", UUID::class.java))
    }

    @Test
    fun `거래 화면에서 결제 거래를 지우면 결제가 미완료로 돌아간다`() {
        val userId = createUser()
        val payment = paymentFor(userId)
        val transactionId =
            json.readTree(pay(userId, payment).andReturn().response.contentAsString)["transactionId"].asString()

        mockMvc
            .delete(
                "/api/v1/transactions/$transactionId",
            ) { with(asUser(userId)) }
            .andExpect { status { isNoContent() } }

        mockMvc.get("/api/v1/subscription-payments?month=2026-12") { with(asUser(userId)) }.andExpect {
            jsonPath("$[0].paid") { value(false) }
        }
    }

    @Test
    fun `일반 거래는 subscriptionPaymentId가 null이다`() {
        val userId = createUser()
        val id = createTransaction(userId, createCategory(userId), 100, DEFAULT_NOW)

        mockMvc.get("/api/v1/transactions/$id") { with(asUser(userId)) }.andExpect {
            jsonPath("$.subscriptionPaymentId") { value(null) }
        }
        mockMvc.get("/api/v1/transactions?from=2026-12-09&to=2026-12-09") { with(asUser(userId)) }.andExpect {
            jsonPath("$.items[0].subscriptionPaymentId") { value(null) }
        }
    }

    @Test
    fun `다른 사용자의 결제는 완료하거나 취소할 수 없고 목록에도 없다`() {
        val owner = createUser()
        val payment = paymentFor(owner)
        val stranger = createUser()

        listOf(
            pay(stranger, payment),
            mockMvc.delete("/api/v1/subscription-payments/$payment/pay") { with(asUser(stranger)) },
        ).forEach {
            it.andExpect {
                status { isNotFound() }
                jsonPath("$.code") { value("SUBSCRIPTION_PAYMENT_NOT_FOUND") }
            }
        }
        mockMvc.get("/api/v1/subscription-payments?month=2026-12") { with(asUser(stranger)) }.andExpect {
            jsonPath("$.length()") { value(0) }
        }
        assertEquals(0, jdbc.queryForObject("select count(*) from transaction", Int::class.java))
    }

    @Test
    fun `월이 없거나 형식이 틀리면 INVALID_INPUT`() {
        val userId = createUser()

        listOf("", "?month=2026-13", "?month=2026-12-01").forEach { query ->
            mockMvc.get("/api/v1/subscription-payments$query") { with(asUser(userId)) }.andExpect {
                status { isBadRequest() }
                jsonPath("$.code") { value("INVALID_INPUT") }
            }
        }
    }

    private fun paymentFor(userId: UUID): UUID {
        val subscription = createSubscription(userId, createCategory(userId), name = "Netflix")
        return createPayment(subscription, LocalDate.of(2026, 12, 9))
    }

    private fun pay(
        userId: UUID,
        payment: UUID,
    ) = mockMvc.post("/api/v1/subscription-payments/$payment/pay") { with(asUser(userId)) }
}
