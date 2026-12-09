package app.yechan.oneday.global.security

import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.http.HttpHeaders
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.web.filter.OncePerRequestFilter

// Not a bean on purpose: Spring Boot would also register it as a servlet filter.
class BearerTokenFilter(
    private val authenticators: List<BearerTokenAuthenticator>,
) : OncePerRequestFilter() {
    override fun doFilterInternal(
        request: HttpServletRequest,
        response: HttpServletResponse,
        filterChain: FilterChain,
    ) {
        val token = bearerToken(request)
        if (token != null && SecurityContextHolder.getContext().authentication == null) {
            authenticators.firstNotNullOfOrNull { it.authenticate(token) }?.let { authentication ->
                SecurityContextHolder.getContext().authentication = authentication
            }
        }
        filterChain.doFilter(request, response)
    }

    private fun bearerToken(request: HttpServletRequest): String? {
        val header = request.getHeader(HttpHeaders.AUTHORIZATION) ?: return null
        if (!header.startsWith(PREFIX, ignoreCase = true)) return null
        return header.substring(PREFIX.length).trim().takeIf { it.isNotEmpty() && it.length <= MAX_TOKEN_LENGTH }
    }

    private companion object {
        const val PREFIX = "Bearer "
        const val MAX_TOKEN_LENGTH = 128
    }
}
