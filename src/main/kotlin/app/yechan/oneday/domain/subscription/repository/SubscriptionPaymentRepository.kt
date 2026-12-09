package app.yechan.oneday.domain.subscription.repository

import app.yechan.oneday.domain.subscription.entity.SubscriptionPayment
import jakarta.persistence.LockModeType
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

interface SubscriptionPaymentRepository : JpaRepository<SubscriptionPayment, UUID> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query(
        """
        select p from SubscriptionPayment p
        where p.id = :id and p.subscriptionId in (select s.id from Subscription s where s.userId = :userId)
        """,
    )
    fun findForUpdate(
        id: UUID,
        userId: UUID,
    ): SubscriptionPayment?

    @Query(
        """
        select p from SubscriptionPayment p
        where p.subscriptionId in (select s.id from Subscription s where s.userId = :userId)
          and p.billingDate >= :from and p.billingDate <= :to
        order by p.billingDate, p.id
        """,
    )
    fun findAllForUser(
        userId: UUID,
        from: LocalDate,
        to: LocalDate,
    ): List<SubscriptionPayment>

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    fun findBySubscriptionIdAndBillingDate(
        subscriptionId: UUID,
        billingDate: LocalDate,
    ): SubscriptionPayment?

    @Query("select max(p.billingDate) from SubscriptionPayment p where p.subscriptionId = :subscriptionId")
    fun lastBillingDate(subscriptionId: UUID): LocalDate?

    @Modifying
    @Query(
        """
        insert into subscription_payment (id, subscription_id, billing_date, amount, created_at, updated_at)
        values (:id, :subscriptionId, :billingDate, :amount, :now, :now)
        on conflict (subscription_id, billing_date) do nothing
        """,
        nativeQuery = true,
    )
    fun insertIfAbsent(
        id: UUID,
        subscriptionId: UUID,
        billingDate: LocalDate,
        amount: Long,
        now: Instant,
    ): Int
}
