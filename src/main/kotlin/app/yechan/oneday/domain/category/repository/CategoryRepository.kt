package app.yechan.oneday.domain.category.repository

import app.yechan.oneday.domain.category.dto.CategoryType
import app.yechan.oneday.domain.category.entity.Category
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import java.util.UUID

interface CategoryRepository : JpaRepository<Category, UUID> {
    fun findByIdAndUserId(
        id: UUID,
        userId: UUID,
    ): Category?

    fun findAllByUserIdOrderByTypeAscSortOrderAscCreatedAtAsc(userId: UUID): List<Category>

    fun findAllByUserIdAndTypeOrderBySortOrderAscCreatedAtAsc(
        userId: UUID,
        type: CategoryType,
    ): List<Category>

    fun findAllByUserIdAndIdIn(
        userId: UUID,
        ids: Collection<UUID>,
    ): List<Category>

    fun countByUserId(userId: UUID): Long

    @Query("select coalesce(max(c.sortOrder), -1) from Category c where c.userId = :userId and c.type = :type")
    fun maxSortOrder(
        userId: UUID,
        type: CategoryType,
    ): Int

    @Query("select c from Category c where c.userId = :userId and c.type = :type and lower(c.name) = lower(:name)")
    fun findNamed(
        userId: UUID,
        type: CategoryType,
        name: String,
    ): Category?
}
