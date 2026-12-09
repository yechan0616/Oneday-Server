package app.yechan.oneday.domain.transaction.service

import app.yechan.oneday.domain.transaction.entity.TransactionContent
import java.security.MessageDigest

object RequestFingerprint {
    // Cleaned values, so retries that differ only in whitespace still match.
    fun of(content: TransactionContent): ByteArray {
        val fields = listOf(content.categoryId, content.amount, content.occurredAt, content.title, content.memo)
        val canonical = fields.joinToString(SEPARATOR) { it?.toString() ?: NULL }
        return MessageDigest.getInstance("SHA-256").digest(canonical.toByteArray())
    }

    private const val SEPARATOR = "\u0000"
    private const val NULL = "\u0001"
}
