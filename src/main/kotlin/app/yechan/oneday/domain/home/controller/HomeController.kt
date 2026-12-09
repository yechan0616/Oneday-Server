package app.yechan.oneday.domain.home.controller

import app.yechan.oneday.domain.home.dto.HomeResponse
import app.yechan.oneday.domain.home.service.Home
import app.yechan.oneday.global.security.AuthenticatedUser
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RestController

@RestController
class HomeController(
    private val home: Home,
) {
    @GetMapping("/api/v1/home")
    fun get(
        @AuthenticationPrincipal user: AuthenticatedUser,
    ): HomeResponse = home.of(user.id)
}
