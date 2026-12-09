package app.yechan.oneday.domain.subscription.entity

import app.yechan.oneday.global.common.entity.BaseEntity
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Table
import java.time.LocalDate
import java.util.UUID

@Entity
@Table(name = "subscription_payment")
class SubscriptionPayment(
    @Column(nullable = false, updatable = false)
    val subscriptionId: UUID,
    @Column(nullable = false, updatable = false)
    val billingDate: LocalDate,
    @Column(nullable = false, updatable = false)
    val amount: Long,
) : BaseEntity() {
    var transactionId: UUID? = null
        protected set

    val isPaid: Boolean get() = transactionId != null

    fun markPaid(transactionId: UUID) {
        this.transactionId = transactionId
    }

    fun markUnpaid() {
        transactionId = null
    }
}
