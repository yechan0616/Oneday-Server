package app.yechan.oneday.domain.transaction.controller

import app.yechan.oneday.domain.category.dto.CategoryType
import app.yechan.oneday.domain.transaction.dto.TransactionResponse
import app.yechan.oneday.domain.transaction.dto.WriteTransactionRequest
import app.yechan.oneday.domain.transaction.service.Transactions
import app.yechan.oneday.global.common.response.PageResponse
import app.yechan.oneday.global.security.AuthenticatedUser
import jakarta.validation.Valid
import jakarta.validation.constraints.Max
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.Pattern
import org.springframework.http.ResponseEntity
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestHeader
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import java.net.URI
import java.time.LocalDate
import java.util.UUID

@RestController
@RequestMapping("/api/v1/transactions")
class TransactionController(
    private val transactions: Transactions,
) {
    @PostMapping
    fun create(
        @AuthenticationPrincipal user: AuthenticatedUser,
        @RequestHeader(IDEMPOTENCY_KEY, required = false) @Pattern(regexp = "[A-Za-z0-9_-]{1,64}") idempotencyKey:
            String?,
        @Valid @RequestBody request: WriteTransactionRequest,
    ): ResponseEntity<TransactionResponse> {
        val created = transactions.create(user.id, request.toDraft(), idempotencyKey)
        if (!created.isNew) return ResponseEntity.ok(created.transaction)
        return ResponseEntity
            .created(URI.create("/api/v1/transactions/${created.transaction.id}"))
            .body(created.transaction)
    }

    @GetMapping
    fun list(
        @AuthenticationPrincipal user: AuthenticatedUser,
        @RequestParam from: LocalDate,
        @RequestParam to: LocalDate,
        @RequestParam(required = false) categoryId: UUID?,
        @RequestParam(required = false) type: CategoryType?,
        @RequestParam(defaultValue = "0") @Min(0) @Max(10_000) page: Int,
        @RequestParam(defaultValue = "30") @Min(1) @Max(100) size: Int,
    ): PageResponse<TransactionResponse> = transactions.list(user.id, from, to, categoryId, type, page, size)

    @GetMapping("/{id}")
    fun get(
        @AuthenticationPrincipal user: AuthenticatedUser,
        @PathVariable id: UUID,
    ): TransactionResponse = transactions.get(user.id, id)

    @PutMapping("/{id}")
    fun rewrite(
        @AuthenticationPrincipal user: AuthenticatedUser,
        @PathVariable id: UUID,
        @Valid @RequestBody request: WriteTransactionRequest,
    ): TransactionResponse = transactions.rewrite(user.id, id, request.toDraft())

    @DeleteMapping("/{id}")
    fun delete(
        @AuthenticationPrincipal user: AuthenticatedUser,
        @PathVariable id: UUID,
    ): ResponseEntity<Unit> {
        transactions.delete(user.id, id)
        return ResponseEntity.noContent().build()
    }

    private companion object {
        const val IDEMPOTENCY_KEY = "Idempotency-Key"
    }
}
