package app.yechan.oneday.domain.stats.controller

import app.yechan.oneday.domain.stats.dto.MonthStatsResponse
import app.yechan.oneday.domain.stats.dto.YearStatsResponse
import app.yechan.oneday.domain.stats.service.MonthStats
import app.yechan.oneday.domain.stats.service.YearStats
import app.yechan.oneday.global.security.AuthenticatedUser
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import java.time.YearMonth

@RestController
@RequestMapping("/api/v1/stats")
class StatsController(
    private val monthStats: MonthStats,
    private val yearStats: YearStats,
) {
    @GetMapping("/months/{month}")
    fun month(
        @AuthenticationPrincipal user: AuthenticatedUser,
        @PathVariable month: YearMonth,
    ): MonthStatsResponse = monthStats.of(user.id, month)

    @GetMapping("/years/{year}")
    fun year(
        @AuthenticationPrincipal user: AuthenticatedUser,
        @PathVariable year: Int,
    ): YearStatsResponse = yearStats.of(user.id, year)
}
