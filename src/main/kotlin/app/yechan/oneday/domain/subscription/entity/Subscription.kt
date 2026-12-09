package app.yechan.oneday.domain.subscription.entity

import app.yechan.oneday.domain.subscription.dto.BillingCycle
import app.yechan.oneday.global.common.entity.BaseEntity
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.Table
import java.time.LocalDate
import java.util.UUID

@Entity
@Table(name = "subscription")
class Subscription(
    @Column(nullable = false, updatable = false)
    val userId: UUID,
    plan: SubscriptionPlan,
) : BaseEntity() {
    @Column(nullable = false)
    var categoryId: UUID = plan.categoryId
        protected set

    @Column(nullable = false, length = 40)
    var name: String = plan.name
        protected set

    @Column(nullable = false)
    var amount: Long = plan.amount
        protected set

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    var cycle: BillingCycle = plan.cycle
        protected set

    @Column(nullable = false)
    var billingDay: Int = plan.billingDay
        protected set

    @Column(nullable = false)
    var startDate: LocalDate = plan.startDate
        protected set

    @Column(nullable = false)
    var autoPay: Boolean = plan.autoPay
        protected set

    @Column(nullable = false)
    var active: Boolean = plan.active
        protected set

    var resumedOn: LocalDate? = null
        protected set

    // Payments missed while paused are never filled in, so turning it back on records where billing restarts.
    fun rewrite(
        plan: SubscriptionPlan,
        today: LocalDate,
    ) {
        if (!active && plan.active) resumedOn = today
        categoryId = plan.categoryId
        name = plan.name
        amount = plan.amount
        cycle = plan.cycle
        billingDay = plan.billingDay
        startDate = plan.startDate
        autoPay = plan.autoPay
        active = plan.active
    }

    fun schedule() = BillingSchedule(cycle, billingDay, startDate)

    fun firstBillableDate(): LocalDate = maxOf(startDate, resumedOn ?: startDate)
}

class SubscriptionPlan(
    val categoryId: UUID,
    val name: String,
    val amount: Long,
    val cycle: BillingCycle,
    val billingDay: Int,
    val startDate: LocalDate,
    val autoPay: Boolean,
    val active: Boolean,
) {
    init {
        require(name.length in 1..NAME_MAX) { "Name is out of range" }
        require(amount in 1L..1_000_000_000L) { "Amount is out of range" }
        require(billingDay in 1..31) { "Billing day is out of range" }
    }

    companion object {
        const val NAME_MAX = 40
    }
}
