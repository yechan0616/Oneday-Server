package app.yechan.oneday.domain.budget.controller

import app.yechan.oneday.domain.budget.dto.BudgetResponse
import app.yechan.oneday.domain.budget.dto.BudgetSuggestionResponse
import app.yechan.oneday.domain.budget.dto.SetBudgetRequest
import app.yechan.oneday.domain.budget.service.BudgetSuggestions
import app.yechan.oneday.domain.budget.service.Budgets
import app.yechan.oneday.global.security.AuthenticatedUser
import jakarta.validation.Valid
import org.springframework.http.ResponseEntity
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import java.time.YearMonth

@RestController
@RequestMapping("/api/v1/budgets/{month}")
class BudgetController(
    private val budgets: Budgets,
    private val suggestions: BudgetSuggestions,
) {
    @GetMapping
    fun get(
        @AuthenticationPrincipal user: AuthenticatedUser,
        @PathVariable month: YearMonth,
    ): BudgetResponse = budgets.get(user.id, month)

    @PutMapping
    fun set(
        @AuthenticationPrincipal user: AuthenticatedUser,
        @PathVariable month: YearMonth,
        @Valid @RequestBody request: SetBudgetRequest,
    ): BudgetResponse = budgets.set(user.id, month, checkNotNull(request.amount))

    @DeleteMapping
    fun delete(
        @AuthenticationPrincipal user: AuthenticatedUser,
        @PathVariable month: YearMonth,
    ): ResponseEntity<Unit> {
        budgets.delete(user.id, month)
        return ResponseEntity.noContent().build()
    }

    @GetMapping("/suggestion")
    fun suggestion(
        @AuthenticationPrincipal user: AuthenticatedUser,
        @PathVariable month: YearMonth,
    ): BudgetSuggestionResponse = suggestions.suggest(user.id, month)

    @PostMapping("/suggestion/accept")
    fun accept(
        @AuthenticationPrincipal user: AuthenticatedUser,
        @PathVariable month: YearMonth,
    ): BudgetResponse = suggestions.accept(user.id, month)

    @PostMapping("/suggestion/dismiss")
    fun dismiss(
        @AuthenticationPrincipal user: AuthenticatedUser,
        @PathVariable month: YearMonth,
    ): ResponseEntity<Unit> {
        suggestions.dismiss(user.id, month)
        return ResponseEntity.noContent().build()
    }
}
