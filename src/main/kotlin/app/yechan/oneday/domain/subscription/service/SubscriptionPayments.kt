package app.yechan.oneday.domain.subscription.service

import app.yechan.oneday.domain.subscription.dto.SubscriptionPaymentResponse
import app.yechan.oneday.domain.subscription.entity.Subscription
import app.yechan.oneday.domain.subscription.entity.SubscriptionPayment
import app.yechan.oneday.domain.subscription.exception.SubscriptionErrorCode
import app.yechan.oneday.domain.subscription.repository.SubscriptionPaymentRepository
import app.yechan.oneday.domain.subscription.repository.SubscriptionRepository
import app.yechan.oneday.domain.transaction.dto.TransactionDraft
import app.yechan.oneday.domain.transaction.service.Transactions
import app.yechan.oneday.global.common.time.SEOUL
import app.yechan.oneday.global.error.BusinessException
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.LocalTime
import java.time.YearMonth
import java.util.UUID

@Service
class SubscriptionPayments(
    private val payments: SubscriptionPaymentRepository,
    private val subscriptions: SubscriptionRepository,
    private val transactions: Transactions,
) {
    @Transactional(readOnly = true)
    fun list(
        userId: UUID,
        month: YearMonth,
    ): List<SubscriptionPaymentResponse> {
        val found = payments.findAllForUser(userId, month.atDay(1), month.atEndOfMonth())
        val names = subscriptions.findAllByUserId(userId).associate { it.id to it.name }
        return found.map { it.toResponse(checkNotNull(names[it.subscriptionId])) }
    }

    @Transactional
    fun pay(
        userId: UUID,
        id: UUID,
    ): SubscriptionPaymentResponse {
        val payment = require(userId, id)
        val subscription = checkNotNull(subscriptions.findByIdAndUserId(payment.subscriptionId, userId))
        pay(subscription, payment)
        return payment.toResponse(subscription.name)
    }

    @Transactional
    fun unpay(
        userId: UUID,
        id: UUID,
    ) {
        val payment = require(userId, id)
        val transactionId = payment.transactionId ?: return
        payment.markUnpaid()
        payments.flush()
        transactions.delete(userId, transactionId)
    }

    // Runs inside the caller's transaction, with the payment row already locked.
    fun pay(
        subscription: Subscription,
        payment: SubscriptionPayment,
    ) {
        if (payment.isPaid) return
        val occurredAt =
            payment.billingDate
                .atTime(PAID_AT)
                .atZone(SEOUL)
                .toInstant()
        val draft = TransactionDraft(subscription.categoryId, payment.amount, occurredAt, subscription.name, null)
        payment.markPaid(transactions.create(subscription.userId, draft, null).transaction.id)
    }

    private fun require(
        userId: UUID,
        id: UUID,
    ): SubscriptionPayment =
        payments.findForUpdate(id, userId)
            ?: throw BusinessException(SubscriptionErrorCode.SUBSCRIPTION_PAYMENT_NOT_FOUND)

    private fun SubscriptionPayment.toResponse(subscriptionName: String) =
        SubscriptionPaymentResponse(id, subscriptionId, subscriptionName, billingDate, amount, isPaid, transactionId)

    private companion object {
        val PAID_AT: LocalTime = LocalTime.of(9, 0)
    }
}
