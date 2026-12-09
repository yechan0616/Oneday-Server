package app.yechan.oneday.domain.transaction.dto

import app.yechan.oneday.domain.category.dto.CategoryResponse
import app.yechan.oneday.domain.category.dto.CategoryType
import jakarta.validation.constraints.Max
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.NotNull
import jakarta.validation.constraints.Size
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.util.UUID

data class WriteTransactionRequest(
    @field:NotNull val categoryId: UUID?,
    @field:NotNull @field:Min(1) @field:Max(1_000_000_000) val amount: Long?,
    @field:NotNull val occurredAt: Instant?,
    @field:Size(max = 40) val title: String? = null,
    @field:Size(max = 500) val memo: String? = null,
) {
    override fun toString() = "WriteTransactionRequest(categoryId=$categoryId, occurredAt=$occurredAt)"

    fun toDraft() =
        TransactionDraft(
            checkNotNull(categoryId),
            checkNotNull(amount),
            checkNotNull(occurredAt),
            title,
            memo,
        )
}

data class TransactionResponse(
    val id: UUID,
    val type: CategoryType,
    val amount: Long,
    val occurredAt: Instant,
    val title: String?,
    val memo: String?,
    val category: TransactionCategory,
    val subscriptionPaymentId: UUID?,
) {
    override fun toString() = "TransactionResponse(id=$id)"
}

data class TransactionCategory(
    val id: UUID,
    val key: String?,
    val name: String?,
) {
    companion object {
        fun of(category: CategoryResponse) = TransactionCategory(category.id, category.key, category.name)
    }
}

class CreatedTransaction(
    val transaction: TransactionResponse,
    val isNew: Boolean,
)

data class TypeTotals(
    val income: Long,
    val expense: Long,
    val incomeCount: Int = 0,
    val expenseCount: Int = 0,
)

data class DailyTotal(
    val date: LocalDate,
    val income: Long,
    val expense: Long,
)

data class MonthlyTotal(
    val month: YearMonth,
    val income: Long,
    val expense: Long,
)

data class CategoryTotal(
    val category: TransactionCategory,
    val amount: Long,
)

class TransactionDraft(
    val categoryId: UUID,
    val amount: Long,
    val occurredAt: Instant,
    val title: String?,
    val memo: String?,
)
