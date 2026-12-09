package app.yechan.oneday.domain.subscription.controller

import app.yechan.oneday.domain.subscription.dto.SubscriptionPaymentResponse
import app.yechan.oneday.domain.subscription.dto.SubscriptionResponse
import app.yechan.oneday.domain.subscription.dto.SubscriptionSummaryResponse
import app.yechan.oneday.domain.subscription.dto.WriteSubscriptionRequest
import app.yechan.oneday.domain.subscription.service.SubscriptionPayments
import app.yechan.oneday.domain.subscription.service.Subscriptions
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
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import java.net.URI
import java.time.YearMonth
import java.util.UUID

@RestController
@RequestMapping("/api/v1/subscriptions")
class SubscriptionController(
    private val subscriptions: Subscriptions,
) {
    @GetMapping
    fun list(
        @AuthenticationPrincipal user: AuthenticatedUser,
    ): List<SubscriptionResponse> = subscriptions.list(user.id)

    @GetMapping("/summary")
    fun summary(
        @AuthenticationPrincipal user: AuthenticatedUser,
        @RequestParam month: YearMonth,
    ): SubscriptionSummaryResponse = subscriptions.summary(user.id, month)

    @PostMapping
    fun create(
        @AuthenticationPrincipal user: AuthenticatedUser,
        @Valid @RequestBody request: WriteSubscriptionRequest,
    ): ResponseEntity<SubscriptionResponse> {
        val created = subscriptions.create(user.id, request.toDraft())
        return ResponseEntity.created(URI.create("/api/v1/subscriptions/${created.id}")).body(created)
    }

    @GetMapping("/{id}")
    fun get(
        @AuthenticationPrincipal user: AuthenticatedUser,
        @PathVariable id: UUID,
    ): SubscriptionResponse = subscriptions.get(user.id, id)

    @PutMapping("/{id}")
    fun rewrite(
        @AuthenticationPrincipal user: AuthenticatedUser,
        @PathVariable id: UUID,
        @Valid @RequestBody request: WriteSubscriptionRequest,
    ): SubscriptionResponse = subscriptions.rewrite(user.id, id, request.toDraft())

    @DeleteMapping("/{id}")
    fun delete(
        @AuthenticationPrincipal user: AuthenticatedUser,
        @PathVariable id: UUID,
    ): ResponseEntity<Unit> {
        subscriptions.delete(user.id, id)
        return ResponseEntity.noContent().build()
    }
}

@RestController
@RequestMapping("/api/v1/subscription-payments")
class SubscriptionPaymentController(
    private val payments: SubscriptionPayments,
) {
    @GetMapping
    fun list(
        @AuthenticationPrincipal user: AuthenticatedUser,
        @RequestParam month: YearMonth,
    ): List<SubscriptionPaymentResponse> = payments.list(user.id, month)

    @PostMapping("/{id}/pay")
    fun pay(
        @AuthenticationPrincipal user: AuthenticatedUser,
        @PathVariable id: UUID,
    ): SubscriptionPaymentResponse = payments.pay(user.id, id)

    @DeleteMapping("/{id}/pay")
    fun unpay(
        @AuthenticationPrincipal user: AuthenticatedUser,
        @PathVariable id: UUID,
    ): ResponseEntity<Unit> {
        payments.unpay(user.id, id)
        return ResponseEntity.noContent().build()
    }
}
