package app.yechan.oneday.domain.subscription.dto

import com.fasterxml.jackson.annotation.JsonValue

enum class BillingCycle {
    MONTHLY,
    YEARLY,
    ;

    @JsonValue
    fun json(): String = name.lowercase()
}
