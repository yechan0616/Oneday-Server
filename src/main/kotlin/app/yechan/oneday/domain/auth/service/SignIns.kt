package app.yechan.oneday.domain.auth.service

import app.yechan.oneday.domain.auth.client.AppleIdentityVerifier
import app.yechan.oneday.domain.auth.dto.SessionResponse
import app.yechan.oneday.domain.category.service.Categories
import app.yechan.oneday.domain.user.service.Users
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.stereotype.Service
import org.springframework.transaction.support.TransactionTemplate

@Service
class AppleSignIn(
    private val verifier: AppleIdentityVerifier,
    private val signIns: SignIns,
) {
    // The Apple key lookup stays outside any transaction.
    fun signIn(
        identityToken: String,
        rawNonce: String,
        name: String?,
    ): SessionResponse = signIns.start(verifier.verify(identityToken, rawNonce), name)
}

@Service
class SignIns(
    private val users: Users,
    private val categories: Categories,
    private val sessions: UserSessions,
    private val transactions: TransactionTemplate,
) {
    fun startDev(key: String): SessionResponse = start("$DEV_PREFIX$key", name = null)

    // Two first sign-ins with the same sub race on the unique key; the loser retries and finds the winner.
    fun start(
        appleSub: String,
        name: String?,
    ): SessionResponse =
        try {
            attempt(appleSub, name)
        } catch (_: DataIntegrityViolationException) {
            attempt(appleSub, name)
        }

    private fun attempt(
        appleSub: String,
        name: String?,
    ): SessionResponse =
        checkNotNull(
            transactions.execute {
                val existing = users.findByAppleSub(appleSub)
                val user = existing ?: users.register(appleSub, name).also { categories.createDefaults(it.id) }
                val session = sessions.open(user.id)
                SessionResponse(session.token, session.expiresAt, user, isNewUser = existing == null)
            },
        )

    private companion object {
        const val DEV_PREFIX = "dev:"
    }
}
