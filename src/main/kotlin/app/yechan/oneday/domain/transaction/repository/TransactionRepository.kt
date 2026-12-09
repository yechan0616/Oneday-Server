package app.yechan.oneday.domain.transaction.repository

import app.yechan.oneday.domain.transaction.entity.Transaction
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.JpaSpecificationExecutor
import java.util.UUID

interface TransactionRepository :
    JpaRepository<Transaction, UUID>,
    JpaSpecificationExecutor<Transaction> {
    fun findByIdAndUserId(
        id: UUID,
        userId: UUID,
    ): Transaction?

    fun findByUserIdAndIdempotencyKey(
        userId: UUID,
        idempotencyKey: String,
    ): Transaction?
}
