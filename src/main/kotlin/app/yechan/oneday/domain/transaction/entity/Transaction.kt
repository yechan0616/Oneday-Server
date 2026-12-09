package app.yechan.oneday.domain.transaction.entity

import app.yechan.oneday.domain.category.dto.CategoryType
import app.yechan.oneday.global.common.entity.BaseEntity
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.Table
import java.time.Instant
import java.util.UUID

@Entity
@Table(name = "transaction")
class Transaction(
    @Column(nullable = false, updatable = false)
    val userId: UUID,
    content: TransactionContent,
    @Column(updatable = false, length = 64)
    val idempotencyKey: String? = null,
    @Column(updatable = false)
    val requestHash: ByteArray? = null,
) : BaseEntity() {
    @Column(nullable = false)
    var categoryId: UUID = content.categoryId
        protected set

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    var type: CategoryType = content.type
        protected set

    @Column(nullable = false)
    var amount: Long = content.amount
        protected set

    @Column(nullable = false)
    var occurredAt: Instant = content.occurredAt
        protected set

    @Column(length = 40)
    var title: String? = content.title
        protected set

    @Column(length = 500)
    var memo: String? = content.memo
        protected set

    fun rewrite(content: TransactionContent) {
        categoryId = content.categoryId
        type = content.type
        amount = content.amount
        occurredAt = content.occurredAt
        title = content.title
        memo = content.memo
    }
}

class TransactionContent(
    val categoryId: UUID,
    val type: CategoryType,
    val amount: Long,
    val occurredAt: Instant,
    val title: String?,
    val memo: String?,
) {
    init {
        require(amount in AMOUNT_RANGE) { "Amount is out of range" }
        require(title == null || title.length in 1..TITLE_MAX) { "Title is out of range" }
        require(memo == null || memo.length in 1..MEMO_MAX) { "Memo is out of range" }
    }

    companion object {
        const val TITLE_MAX = 40
        const val MEMO_MAX = 500
        val AMOUNT_RANGE = 1L..1_000_000_000L

        fun cleanTitle(raw: String?): String? = raw?.filterNot { it.isISOControl() }?.trim()?.ifEmpty { null }

        // Memos keep line breaks and tabs; every other control character is dropped.
        fun cleanMemo(raw: String?): String? =
            raw?.filterNot { it.isISOControl() && it != '\n' && it != '\t' }?.trim()?.ifEmpty { null }
    }
}
