package app.yechan.oneday.domain.subscription.repository

import app.yechan.oneday.domain.subscription.entity.Subscription
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import java.util.UUID

interface SubscriptionRepository : JpaRepository<Subscription, UUID> {
    fun findByIdAndUserId(
        id: UUID,
        userId: UUID,
    ): Subscription?

    fun findAllByUserId(userId: UUID): List<Subscription>

    fun countByUserId(userId: UUID): Long

    @Query("select s.id from Subscription s where s.active = true order by s.id")
    fun findActiveIds(): List<UUID>
}
