package app.yechan.oneday.domain.auth.service

import app.yechan.oneday.domain.auth.config.AuthProperties
import app.yechan.oneday.domain.auth.dto.IssuedSession
import app.yechan.oneday.domain.auth.entity.UserSession
import app.yechan.oneday.domain.auth.repository.UserSessionRepository
import app.yechan.oneday.global.security.AuthenticatedUser
import app.yechan.oneday.global.security.BearerTokenAuthenticator
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.security.core.Authentication
import org.springframework.stereotype.Component
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.security.MessageDigest
import java.security.SecureRandom
import java.time.Clock
import java.time.Duration
import java.util.Base64
import java.util.UUID

@Service
class UserSessions(
    private val sessions: UserSessionRepository,
    private val properties: AuthProperties,
    private val clock: Clock,
) {
    private val random = SecureRandom()

    @Transactional
    fun open(userId: UUID): IssuedSession {
        val now = clock.instant()
        val token =
            PREFIX +
                Base64.getUrlEncoder().withoutPadding().encodeToString(ByteArray(TOKEN_BYTES).also(random::nextBytes))
        val session =
            sessions.save(
                UserSession(
                    userId = userId,
                    tokenHash = hash(token),
                    expiresAt = now.plus(properties.session.absoluteTimeout),
                    lastUsedAt = now,
                ),
            )
        return IssuedSession(token, session.expiresAt)
    }

    @Transactional
    fun authenticate(token: String): AuthenticatedUser? {
        if (!token.startsWith(PREFIX)) return null
        val session = sessions.findByTokenHash(hash(token)) ?: return null
        val now = clock.instant()
        if (!session.isActive(now, properties.session.idleTimeout)) return null
        if (!session.lastUsedAt.plus(TOUCH_INTERVAL).isAfter(now)) session.touch(now)
        return AuthenticatedUser(session.userId, session.id)
    }

    @Transactional
    fun close(sessionId: UUID) {
        sessions.deleteById(sessionId)
    }

    @Transactional
    fun deleteInactive(): Int {
        val now = clock.instant()
        return sessions.deleteInactive(now, now.minus(properties.session.idleTimeout))
    }

    private fun hash(token: String): ByteArray = MessageDigest.getInstance("SHA-256").digest(token.toByteArray())

    private companion object {
        const val PREFIX = "od_"
        const val TOKEN_BYTES = 32
        val TOUCH_INTERVAL: Duration = Duration.ofMinutes(5)
    }
}

@Component
class SessionAuthenticator(
    private val sessions: UserSessions,
) : BearerTokenAuthenticator {
    override fun authenticate(token: String): Authentication? = sessions.authenticate(token)?.toAuthentication()
}

@Component
class SessionHousekeeping(
    private val sessions: UserSessions,
) {
    @Scheduled(cron = "0 0 5 * * *", zone = "Asia/Seoul")
    fun deleteInactive() {
        sessions.deleteInactive()
    }
}
