package app.yechan.oneday.domain.budget.repository

import app.yechan.oneday.domain.budget.entity.Budget
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import java.time.LocalDate
import java.util.UUID

interface BudgetRepository : JpaRepository<Budget, UUID> {
    fun findByUserIdAndMonth(
        userId: UUID,
        month: LocalDate,
    ): Budget?

    @Modifying
    @Query("delete from Budget b where b.userId = :userId and b.month = :month")
    fun deleteByUserIdAndMonth(
        userId: UUID,
        month: LocalDate,
    ): Int
}
