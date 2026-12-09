package app.yechan.oneday.global.security

import org.springframework.security.core.Authentication

fun interface BearerTokenAuthenticator {
    fun authenticate(token: String): Authentication?
}
