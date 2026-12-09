package app.yechan.oneday.domain.auth.controller

import app.yechan.oneday.domain.auth.dto.AppleSignInRequest
import app.yechan.oneday.domain.auth.dto.DevSignInRequest
import app.yechan.oneday.domain.auth.dto.SessionResponse
import app.yechan.oneday.domain.auth.service.AppleSignIn
import app.yechan.oneday.domain.auth.service.SignIns
import app.yechan.oneday.domain.auth.service.UserSessions
import app.yechan.oneday.global.security.AuthenticatedUser
import jakarta.validation.Valid
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty
import org.springframework.http.CacheControl
import org.springframework.http.ResponseEntity
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RestController

@RestController
class AuthController(
    private val appleSignIn: AppleSignIn,
    private val sessions: UserSessions,
) {
    @PostMapping("/api/v1/auth/apple")
    fun signInWithApple(
        @Valid @RequestBody request: AppleSignInRequest,
    ): ResponseEntity<SessionResponse> =
        ResponseEntity
            .ok()
            .cacheControl(CacheControl.noStore())
            .body(appleSignIn.signIn(request.identityToken, request.nonce, request.name))

    @PostMapping("/api/v1/auth/sign-out")
    fun signOut(
        @AuthenticationPrincipal user: AuthenticatedUser,
    ): ResponseEntity<Unit> {
        sessions.close(user.sessionId)
        return ResponseEntity.noContent().build()
    }
}

@RestController
@ConditionalOnBooleanProperty("app.auth.dev-sign-in.enabled")
class DevAuthController(
    private val signIns: SignIns,
) {
    @PostMapping("/api/v1/auth/dev")
    fun signInAsDev(
        @Valid @RequestBody request: DevSignInRequest,
    ): ResponseEntity<SessionResponse> =
        ResponseEntity
            .ok()
            .cacheControl(CacheControl.noStore())
            .body(signIns.startDev(checkNotNull(request.key)))
}
