package app.yechan.oneday.domain.budget.service

import app.yechan.oneday.domain.budget.dto.BudgetResponse
import app.yechan.oneday.domain.budget.entity.Budget
import app.yechan.oneday.domain.budget.repository.BudgetRepository
import app.yechan.oneday.domain.transaction.service.TransactionSummaries
import app.yechan.oneday.global.common.time.seoulRange
import app.yechan.oneday.global.error.BusinessException
import app.yechan.oneday.global.error.CommonErrorCode
import app.yechan.oneday.global.error.FieldViolation
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.YearMonth
import java.util.UUID

@Service
class Budgets(
    private val budgets: BudgetRepository,
    private val summaries: TransactionSummaries,
) {
    @Transactional(readOnly = true)
    fun get(
        userId: UUID,
        month: YearMonth,
    ): BudgetResponse {
        requireSupported(month)
        return respond(userId, month, budgets.findByUserIdAndMonth(userId, month.atDay(1))?.amount)
    }

    @Transactional(readOnly = true)
    fun exists(
        userId: UUID,
        month: YearMonth,
    ): Boolean = budgets.findByUserIdAndMonth(userId, month.atDay(1)) != null

    @Transactional
    fun set(
        userId: UUID,
        month: YearMonth,
        amount: Long,
    ): BudgetResponse {
        requireSupported(month)
        val existing = budgets.findByUserIdAndMonth(userId, month.atDay(1))
        if (existing == null) budgets.saveAndFlush(Budget(userId, month, amount)) else existing.change(amount)
        return respond(userId, month, amount)
    }

    @Transactional
    fun delete(
        userId: UUID,
        month: YearMonth,
    ) {
        requireSupported(month)
        budgets.deleteByUserIdAndMonth(userId, month.atDay(1))
    }

    private fun respond(
        userId: UUID,
        month: YearMonth,
        amount: Long?,
    ): BudgetResponse {
        val spent = summaries.totals(userId, month.seoulRange()).expense
        val progress = amount?.let { Math.multiplyExact(spent, PERCENT) / it }?.toInt()
        return BudgetResponse(month, amount, spent, amount?.let { it - spent }, progress)
    }

    companion object {
        private const val PERCENT = 100L
        private val SUPPORTED = YearMonth.of(2000, 1)..YearMonth.of(2100, 12)

        fun requireSupported(month: YearMonth) {
            if (month !in SUPPORTED) {
                throw BusinessException(
                    CommonErrorCode.INVALID_INPUT,
                    violations = listOf(FieldViolation("month", "must be between 2000-01 and 2100-12")),
                )
            }
        }
    }
}
