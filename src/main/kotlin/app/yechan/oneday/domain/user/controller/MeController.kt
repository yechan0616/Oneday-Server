package app.yechan.oneday.domain.user.controller

import app.yechan.oneday.domain.user.dto.UpdateMeRequest
import app.yechan.oneday.domain.user.dto.UserResponse
import app.yechan.oneday.domain.user.service.Users
import app.yechan.oneday.global.security.AuthenticatedUser
import jakarta.validation.Valid
import org.springframework.http.ResponseEntity
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/v1/me")
class MeController(
    private val users: Users,
) {
    @GetMapping
    fun get(
        @AuthenticationPrincipal user: AuthenticatedUser,
    ): UserResponse = users.get(user.id)

    @PatchMapping
    fun update(
        @AuthenticationPrincipal user: AuthenticatedUser,
        @Valid @RequestBody request: UpdateMeRequest,
    ): UserResponse = users.rename(user.id, checkNotNull(request.name))

    @DeleteMapping
    fun delete(
        @AuthenticationPrincipal user: AuthenticatedUser,
    ): ResponseEntity<Unit> {
        users.delete(user.id)
        return ResponseEntity.noContent().build()
    }
}
