package app.yechan.oneday.domain.subscription.dto

import app.yechan.oneday.domain.category.dto.CategoryResponse
import jakarta.validation.constraints.Max
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotNull
import jakarta.validation.constraints.Size
import java.time.LocalDate
import java.time.YearMonth
import java.util.UUID

data class WriteSubscriptionRequest(
    @field:NotNull val categoryId: UUID?,
    @field:NotBlank @field:Size(max = 40) val name: String,
    @field:NotNull @field:Min(1) @field:Max(1_000_000_000) val amount: Long?,
    @field:NotNull val cycle: BillingCycle?,
    @field:NotNull @field:Min(1) @field:Max(31) val billingDay: Int?,
    @field:NotNull val startDate: LocalDate?,
    @field:NotNull val autoPay: Boolean?,
    @field:NotNull val active: Boolean?,
) {
    override fun toString() = "WriteSubscriptionRequest(categoryId=$categoryId, cycle=$cycle)"

    fun toDraft() =
        SubscriptionDraft(
            checkNotNull(categoryId),
            name,
            checkNotNull(amount),
            checkNotNull(cycle),
            checkNotNull(billingDay),
            checkNotNull(startDate),
            checkNotNull(autoPay),
            checkNotNull(active),
        )
}

class SubscriptionDraft(
    val categoryId: UUID,
    val name: String,
    val amount: Long,
    val cycle: BillingCycle,
    val billingDay: Int,
    val startDate: LocalDate,
    val autoPay: Boolean,
    val active: Boolean,
)

data class SubscriptionResponse(
    val id: UUID,
    val name: String,
    val amount: Long,
    val cycle: BillingCycle,
    val billingDay: Int,
    val startDate: LocalDate,
    val autoPay: Boolean,
    val active: Boolean,
    val category: SubscriptionCategory,
    val nextBillingDate: LocalDate?,
) {
    override fun toString() = "SubscriptionResponse(id=$id)"
}

data class SubscriptionCategory(
    val id: UUID,
    val key: String?,
    val name: String?,
) {
    companion object {
        fun of(category: CategoryResponse) = SubscriptionCategory(category.id, category.key, category.name)
    }
}

data class SubscriptionPaymentResponse(
    val id: UUID,
    val subscriptionId: UUID,
    val subscriptionName: String,
    val billingDate: LocalDate,
    val amount: Long,
    val paid: Boolean,
    val transactionId: UUID?,
) {
    override fun toString() = "SubscriptionPaymentResponse(id=$id, paid=$paid)"
}

data class SubscriptionSummaryResponse(
    val month: YearMonth,
    val activeCount: Int,
    val monthlyCommitted: Long,
    val paidCount: Int,
    val unpaidCount: Int,
)
