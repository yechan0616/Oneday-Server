package app.yechan.oneday.global.security

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.Authentication
import org.springframework.security.core.authority.SimpleGrantedAuthority
import java.util.UUID

data class AuthenticatedUser(
    val id: UUID,
    val sessionId: UUID,
) {
    fun toAuthentication(): Authentication =
        UsernamePasswordAuthenticationToken.authenticated(
            this,
            null,
            listOf(SimpleGrantedAuthority("ROLE_${SecurityConfig.USER_ROLE}")),
        )
}
