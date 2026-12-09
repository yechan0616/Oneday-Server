package app.yechan.oneday.domain.category.controller

import app.yechan.oneday.domain.category.dto.CategoryResponse
import app.yechan.oneday.domain.category.dto.CreateCategoryRequest
import app.yechan.oneday.domain.category.dto.UpdateCategoryRequest
import app.yechan.oneday.domain.category.entity.CategoryType
import app.yechan.oneday.domain.category.service.Categories
import app.yechan.oneday.global.security.AuthenticatedUser
import jakarta.validation.Valid
import org.springframework.http.ResponseEntity
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import java.net.URI
import java.util.UUID

@RestController
@RequestMapping("/api/v1/categories")
class CategoryController(
    private val categories: Categories,
) {
    @GetMapping
    fun list(
        @AuthenticationPrincipal user: AuthenticatedUser,
        @RequestParam(required = false) type: CategoryType?,
    ): List<CategoryResponse> = categories.list(user.id, type)

    @PostMapping
    fun create(
        @AuthenticationPrincipal user: AuthenticatedUser,
        @Valid @RequestBody request: CreateCategoryRequest,
    ): ResponseEntity<CategoryResponse> {
        val created = categories.create(user.id, checkNotNull(request.type), checkNotNull(request.name))
        return ResponseEntity.created(URI.create("/api/v1/categories/${created.id}")).body(created)
    }

    @PatchMapping("/{id}")
    fun update(
        @AuthenticationPrincipal user: AuthenticatedUser,
        @PathVariable id: UUID,
        @Valid @RequestBody request: UpdateCategoryRequest,
    ): CategoryResponse = categories.update(user.id, id, request.name, request.sortOrder)

    @DeleteMapping("/{id}")
    fun delete(
        @AuthenticationPrincipal user: AuthenticatedUser,
        @PathVariable id: UUID,
    ): ResponseEntity<Unit> {
        categories.delete(user.id, id)
        return ResponseEntity.noContent().build()
    }
}
