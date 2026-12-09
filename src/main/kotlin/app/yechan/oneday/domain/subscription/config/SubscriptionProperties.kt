package app.yechan.oneday.domain.subscription.config

import org.springframework.boot.context.properties.ConfigurationProperties

@ConfigurationProperties(prefix = "app.subscription")
data class SubscriptionProperties(
    val billing: Billing,
) {
    data class Billing(
        val maxBackfill: Int,
    ) {
        init {
            require(maxBackfill in 1..120) { "Billing backfill must be between 1 and 120 payments" }
        }
    }
}
