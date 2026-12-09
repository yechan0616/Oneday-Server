package app.yechan.oneday.domain.category.dto

import app.yechan.oneday.domain.category.entity.CategoryType
import jakarta.validation.constraints.Max
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.NotNull
import jakarta.validation.constraints.Size
import java.util.UUID

data class CategoryResponse(
    val id: UUID,
    val type: CategoryType,
    val key: String?,
    val name: String?,
    val sortOrder: Int,
)

data class CreateCategoryRequest(
    @field:NotNull val type: CategoryType?,
    @field:NotNull @field:Size(max = 40) val name: String?,
)

data class UpdateCategoryRequest(
    @field:Size(max = 40) val name: String? = null,
    @field:Min(0) @field:Max(10_000) val sortOrder: Int? = null,
)
