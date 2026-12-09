package app.yechan.oneday.domain.category.service

import app.yechan.oneday.domain.category.dto.CategoryResponse
import app.yechan.oneday.domain.category.dto.CategoryType
import app.yechan.oneday.domain.category.entity.Category
import app.yechan.oneday.domain.category.entity.CategoryName
import app.yechan.oneday.domain.category.exception.CategoryErrorCode
import app.yechan.oneday.domain.category.repository.CategoryRepository
import app.yechan.oneday.global.error.BusinessException
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

@Service
class Categories(
    private val categories: CategoryRepository,
) {
    @Transactional
    fun createDefaults(userId: UUID) {
        val defaults =
            DefaultCategories.keys.flatMap { (type, keys) ->
                keys.mapIndexed { index, key -> Category.default(userId, type, key, index) }
            }
        categories.saveAll(defaults)
    }

    @Transactional(readOnly = true)
    fun list(
        userId: UUID,
        type: CategoryType?,
    ): List<CategoryResponse> {
        val found =
            if (type == null) {
                categories.findAllByUserIdOrderByTypeAscSortOrderAscCreatedAtAsc(userId)
            } else {
                categories.findAllByUserIdAndTypeOrderBySortOrderAscCreatedAtAsc(userId, type)
            }
        return found.map { it.toResponse() }
    }

    @Transactional(readOnly = true)
    fun get(
        userId: UUID,
        id: UUID,
    ): CategoryResponse = require(userId, id).toResponse()

    @Transactional(readOnly = true)
    fun find(
        userId: UUID,
        ids: Collection<UUID>,
    ): Map<UUID, CategoryResponse> =
        if (ids.isEmpty()) {
            emptyMap()
        } else {
            categories.findAllByUserIdAndIdIn(userId, ids.toSet()).associate { it.id to it.toResponse() }
        }

    @Transactional
    fun create(
        userId: UUID,
        type: CategoryType,
        name: String,
    ): CategoryResponse {
        val parsed = parseName(name)
        if (categories.countByUserId(userId) >= MAX_PER_USER) {
            throw BusinessException(CategoryErrorCode.CATEGORY_LIMIT_REACHED)
        }
        if (categories.findNamed(userId, type, parsed.value) != null) {
            throw BusinessException(CategoryErrorCode.CATEGORY_NAME_TAKEN)
        }
        val category = Category.custom(userId, type, parsed, categories.maxSortOrder(userId, type) + 1)
        return flushing(CategoryErrorCode.CATEGORY_NAME_TAKEN) { categories.saveAndFlush(category) }.toResponse()
    }

    @Transactional
    fun update(
        userId: UUID,
        id: UUID,
        name: String?,
        sortOrder: Int?,
    ): CategoryResponse {
        val category = require(userId, id)
        if (name != null) {
            val parsed = parseName(name)
            val named = categories.findNamed(userId, category.type, parsed.value)
            if (named != null && named.id != category.id) {
                throw BusinessException(CategoryErrorCode.CATEGORY_NAME_TAKEN)
            }
            category.rename(parsed)
        }
        sortOrder?.let(category::moveTo)
        flushing(CategoryErrorCode.CATEGORY_NAME_TAKEN) { categories.flush() }
        return category.toResponse()
    }

    // Transactions and subscriptions point here with on delete restrict, so the database decides "in use".
    @Transactional
    fun delete(
        userId: UUID,
        id: UUID,
    ) {
        val category = require(userId, id)
        flushing(CategoryErrorCode.CATEGORY_IN_USE) {
            categories.delete(category)
            categories.flush()
        }
    }

    private fun require(
        userId: UUID,
        id: UUID,
    ): Category =
        categories.findByIdAndUserId(id, userId) ?: throw BusinessException(CategoryErrorCode.CATEGORY_NOT_FOUND)

    private fun parseName(name: String): CategoryName =
        CategoryName.parse(name) ?: throw BusinessException(CategoryErrorCode.CATEGORY_NAME_INVALID)

    private fun <T> flushing(
        onConflict: CategoryErrorCode,
        block: () -> T,
    ): T =
        try {
            block()
        } catch (ex: DataIntegrityViolationException) {
            throw BusinessException(onConflict, cause = ex)
        }

    private fun Category.toResponse() = CategoryResponse(id, type, defaultKey, name, sortOrder)

    private companion object {
        const val MAX_PER_USER = 100
    }
}
