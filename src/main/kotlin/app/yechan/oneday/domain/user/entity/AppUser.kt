package app.yechan.oneday.domain.user.entity

import app.yechan.oneday.global.common.entity.BaseEntity
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Table

@Entity
@Table(name = "app_user")
class AppUser(
    @Column(nullable = false, updatable = false)
    val appleSub: String,
    name: UserName?,
) : BaseEntity() {
    @Column(length = UserName.MAX_LENGTH)
    var name: String? = name?.value
        protected set

    fun rename(name: UserName) {
        this.name = name.value
    }
}

@JvmInline
value class UserName private constructor(
    val value: String,
) {
    companion object {
        const val MAX_LENGTH = 20

        fun parse(raw: String): UserName? {
            val trimmed = raw.trim()
            if (trimmed.isEmpty() || trimmed.length > MAX_LENGTH) return null
            if (trimmed.any { it.isISOControl() }) return null
            return UserName(trimmed)
        }

        // Apple's name must never fail a sign-in, so it is cleaned up instead of rejected.
        fun lenient(raw: String): UserName? {
            val cleaned = raw.filterNot { it.isISOControl() }.trim().take(MAX_LENGTH)
            return parse(cleaned.dropLastWhile { it.isHighSurrogate() })
        }
    }
}
