package app.yechan.oneday.domain.budget.entity

import app.yechan.oneday.global.common.entity.BaseEntity
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Table
import java.time.LocalDate
import java.time.YearMonth
import java.util.UUID

@Entity
@Table(name = "budget")
class Budget(
    @Column(nullable = false, updatable = false)
    val userId: UUID,
    month: YearMonth,
    amount: Long,
) : BaseEntity() {
    @Column(nullable = false, updatable = false)
    val month: LocalDate = month.atDay(1)

    @Column(nullable = false)
    var amount: Long = amount
        protected set

    init {
        require(amount in AMOUNT_RANGE) { "Budget amount is out of range" }
    }

    fun change(amount: Long) {
        require(amount in AMOUNT_RANGE) { "Budget amount is out of range" }
        this.amount = amount
    }

    private companion object {
        val AMOUNT_RANGE = 1L..1_000_000_000L
    }
}
