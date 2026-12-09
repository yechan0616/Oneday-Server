package app.yechan.oneday.domain.subscription.service

import app.yechan.oneday.domain.subscription.config.SubscriptionProperties
import app.yechan.oneday.domain.subscription.entity.Subscription
import app.yechan.oneday.domain.subscription.repository.SubscriptionPaymentRepository
import app.yechan.oneday.domain.subscription.repository.SubscriptionRepository
import app.yechan.oneday.global.common.time.todayInSeoul
import org.hibernate.id.uuid.UuidVersion7Strategy
import org.slf4j.LoggerFactory
import org.springframework.boot.context.event.ApplicationReadyEvent
import org.springframework.context.event.EventListener
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component
import org.springframework.stereotype.Service
import org.springframework.transaction.support.TransactionTemplate
import java.time.Clock
import java.util.UUID

@Service
class SubscriptionBilling(
    private val subscriptions: SubscriptionRepository,
    private val payments: SubscriptionPaymentRepository,
    private val subscriptionPayments: SubscriptionPayments,
    private val properties: SubscriptionProperties,
    private val transactions: TransactionTemplate,
    private val clock: Clock,
) {
    private val log = LoggerFactory.getLogger(javaClass)

    // One transaction per subscription, so a single bad row does not stop everyone else's billing.
    fun fillAll(): Int {
        val startedAt = clock.millis()
        var failed = 0
        val created =
            subscriptions.findActiveIds().sumOf { id ->
                runCatching { transactions.execute { fill(id) } }
                    .onFailure {
                        failed++
                        log.error("Subscription billing failed: subscriptionId={}", id, it)
                    }.getOrDefault(0)
            }
        log.info(
            "Subscription billing created {} payments ({} failed) in {} ms",
            created,
            failed,
            clock.millis() - startedAt,
        )
        return created
    }

    // Runs inside the caller's transaction.
    fun fill(subscription: Subscription): Int {
        if (!subscription.active) return 0
        val today = clock.todayInSeoul()
        val from =
            maxOf(
                payments.lastBillingDate(subscription.id)?.plusDays(1) ?: subscription.startDate,
                subscription.firstBillableDate(),
            )
        val dates = subscription.schedule().datesBetween(from, today).takeLast(properties.billing.maxBackfill)
        return dates.count { date ->
            val inserted =
                payments.insertIfAbsent(
                    UuidVersion7Strategy.INSTANCE.generateUuid(null),
                    subscription.id,
                    date,
                    subscription.amount,
                    clock.instant(),
                ) ==
                    1
            if (inserted && subscription.autoPay) {
                subscriptionPayments.pay(
                    subscription,
                    checkNotNull(payments.findBySubscriptionIdAndBillingDate(subscription.id, date)),
                )
            }
            inserted
        }
    }

    private fun fill(id: UUID): Int = subscriptions.findById(id).orElse(null)?.let(::fill) ?: 0
}

@Component
class SubscriptionBillingJob(
    private val billing: SubscriptionBilling,
) {
    @EventListener(ApplicationReadyEvent::class)
    fun afterStartup() {
        billing.fillAll()
    }

    @Scheduled(cron = "0 0 3 * * *", zone = "Asia/Seoul")
    fun daily() {
        billing.fillAll()
    }
}
