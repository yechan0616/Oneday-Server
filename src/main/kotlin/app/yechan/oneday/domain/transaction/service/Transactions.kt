package app.yechan.oneday.domain.transaction.service

import app.yechan.oneday.domain.category.dto.CategoryResponse
import app.yechan.oneday.domain.category.dto.CategoryType
import app.yechan.oneday.domain.category.service.Categories
import app.yechan.oneday.domain.transaction.dto.CreatedTransaction
import app.yechan.oneday.domain.transaction.dto.TransactionCategory
import app.yechan.oneday.domain.transaction.dto.TransactionDraft
import app.yechan.oneday.domain.transaction.dto.TransactionResponse
import app.yechan.oneday.domain.transaction.entity.Transaction
import app.yechan.oneday.domain.transaction.entity.TransactionContent
import app.yechan.oneday.domain.transaction.exception.TransactionErrorCode
import app.yechan.oneday.domain.transaction.repository.PaymentLinks
import app.yechan.oneday.domain.transaction.repository.TransactionRepository
import app.yechan.oneday.global.common.response.PageResponse
import app.yechan.oneday.global.common.time.seoulRange
import app.yechan.oneday.global.error.BusinessException
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.Sort
import org.springframework.data.jpa.domain.Specification
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.transaction.support.TransactionTemplate
import java.time.Instant
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.UUID

@Service
class Transactions(
    private val transactions: TransactionRepository,
    private val categories: Categories,
    private val paymentLinks: PaymentLinks,
    private val transactionTemplate: TransactionTemplate,
) {
    fun create(
        userId: UUID,
        draft: TransactionDraft,
        idempotencyKey: String?,
    ): CreatedTransaction {
        val createOrReplay = {
            idempotencyKey?.let { replay(userId, draft, it) }
                ?: CreatedTransaction(insert(userId, draft, idempotencyKey), isNew = true)
        }
        if (idempotencyKey == null) return checkNotNull(inTransaction(createOrReplay))
        return try {
            checkNotNull(inTransaction(createOrReplay))
        } catch (ex: DataIntegrityViolationException) {
            // A concurrent request with the same key won; the failed transaction is gone, so look again in a new one.
            inTransaction { replay(userId, draft, idempotencyKey) } ?: throw ex
        }
    }

    @Transactional(readOnly = true)
    fun list(
        userId: UUID,
        from: LocalDate,
        to: LocalDate,
        categoryId: UUID?,
        type: CategoryType?,
        page: Int,
        size: Int,
    ): PageResponse<TransactionResponse> {
        if (from > to || ChronoUnit.DAYS.between(from, to) >= MAX_RANGE_DAYS) {
            throw BusinessException(TransactionErrorCode.TRANSACTION_RANGE_INVALID)
        }
        val range = seoulRange(from, to)
        val filters =
            listOfNotNull(
                Specification<Transaction> { root, _, cb -> cb.equal(root.get<UUID>("userId"), userId) },
                Specification { root, _, cb -> cb.greaterThanOrEqualTo(root.get("occurredAt"), range.start) },
                Specification { root, _, cb -> cb.lessThan(root.get("occurredAt"), range.endExclusive) },
                categoryId?.let { id -> Specification { root, _, cb -> cb.equal(root.get<UUID>("categoryId"), id) } },
                type?.let { t -> Specification { root, _, cb -> cb.equal(root.get<CategoryType>("type"), t) } },
            )
        val found = transactions.findAll(Specification.allOf(filters), PageRequest.of(page, size, NEWEST))
        val byId = categories.find(userId, found.content.map { it.categoryId })
        val links = paymentLinks.paymentIds(found.content.map { it.id })
        return PageResponse.of(found) { it.toResponse(checkNotNull(byId[it.categoryId]), links[it.id]) }
    }

    @Transactional(readOnly = true)
    fun get(
        userId: UUID,
        id: UUID,
    ): TransactionResponse {
        val transaction = require(userId, id)
        return transaction.toResponse(categories.get(userId, transaction.categoryId))
    }

    @Transactional
    fun rewrite(
        userId: UUID,
        id: UUID,
        draft: TransactionDraft,
    ): TransactionResponse {
        val transaction = require(userId, id)
        val (content, category) = contentOf(userId, draft)
        transaction.rewrite(content)
        return transaction.toResponse(category)
    }

    @Transactional
    fun delete(
        userId: UUID,
        id: UUID,
    ) {
        transactions.delete(require(userId, id))
    }

    private fun insert(
        userId: UUID,
        draft: TransactionDraft,
        idempotencyKey: String?,
    ): TransactionResponse {
        val (content, category) = contentOf(userId, draft)
        val hash = idempotencyKey?.let { RequestFingerprint.of(content) }
        return transactions.saveAndFlush(Transaction(userId, content, idempotencyKey, hash)).toResponse(category)
    }

    private fun replay(
        userId: UUID,
        draft: TransactionDraft,
        idempotencyKey: String,
    ): CreatedTransaction? {
        val existing = transactions.findByUserIdAndIdempotencyKey(userId, idempotencyKey) ?: return null
        val (content, _) = contentOf(userId, draft)
        if (!RequestFingerprint.of(content).contentEquals(existing.requestHash)) {
            throw BusinessException(TransactionErrorCode.TRANSACTION_IDEMPOTENCY_MISMATCH)
        }
        return CreatedTransaction(existing.toResponse(categories.get(userId, existing.categoryId)), isNew = false)
    }

    private fun contentOf(
        userId: UUID,
        draft: TransactionDraft,
    ): Pair<TransactionContent, CategoryResponse> {
        val category = categories.get(userId, draft.categoryId)
        val content =
            TransactionContent(
                categoryId = category.id,
                type = category.type,
                amount = draft.amount,
                occurredAt = draft.occurredAt,
                title = TransactionContent.cleanTitle(draft.title),
                memo = TransactionContent.cleanMemo(draft.memo),
            )
        return content to category
    }

    private fun require(
        userId: UUID,
        id: UUID,
    ): Transaction =
        transactions.findByIdAndUserId(id, userId)
            ?: throw BusinessException(TransactionErrorCode.TRANSACTION_NOT_FOUND)

    private fun <T : Any> inTransaction(block: () -> T?): T? = transactionTemplate.execute { block() }

    private fun Transaction.toResponse(
        category: CategoryResponse,
        subscriptionPaymentId: UUID? = paymentLinks.paymentIds(listOf(id))[id],
    ) = TransactionResponse(
        id,
        type,
        amount,
        occurredAt,
        title,
        memo,
        TransactionCategory.of(category),
        subscriptionPaymentId,
    )

    private companion object {
        const val MAX_RANGE_DAYS = 366L
        val NEWEST: Sort = Sort.by(Sort.Order.desc("occurredAt"), Sort.Order.desc("id"))
    }
}
