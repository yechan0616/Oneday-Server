package app.yechan.oneday.domain.category.entity

import app.yechan.oneday.global.common.entity.BaseEntity
import com.fasterxml.jackson.annotation.JsonValue
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.Table
import java.util.UUID

@Entity
@Table(name = "category")
class Category private constructor(
    @Column(nullable = false, updatable = false)
    val userId: UUID,
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 10)
    val type: CategoryType,
    @Column(updatable = false, length = 30)
    val defaultKey: String?,
    name: CategoryName?,
    sortOrder: Int,
) : BaseEntity() {
    @Column(length = CategoryName.MAX_LENGTH)
    var name: String? = name?.value
        protected set

    @Column(nullable = false)
    var sortOrder: Int = sortOrder
        protected set

    fun rename(name: CategoryName) {
        this.name = name.value
    }

    fun moveTo(sortOrder: Int) {
        require(sortOrder >= 0) { "Sort order must not be negative" }
        this.sortOrder = sortOrder
    }

    companion object {
        fun default(
            userId: UUID,
            type: CategoryType,
            key: String,
            sortOrder: Int,
        ) = Category(userId, type, key, null, sortOrder)

        fun custom(
            userId: UUID,
            type: CategoryType,
            name: CategoryName,
            sortOrder: Int,
        ) = Category(userId, type, null, name, sortOrder)
    }
}

enum class CategoryType {
    EXPENSE,
    INCOME,
    ;

    @JsonValue
    fun json(): String = name.lowercase()
}

@JvmInline
value class CategoryName private constructor(
    val value: String,
) {
    companion object {
        const val MAX_LENGTH = 20

        fun parse(raw: String): CategoryName? {
            val trimmed = raw.trim()
            if (trimmed.isEmpty() || trimmed.length > MAX_LENGTH) return null
            if (trimmed.any { it.isISOControl() }) return null
            return CategoryName(trimmed)
        }
    }
}
