package app.yechan.oneday.domain.user.repository

import app.yechan.oneday.domain.user.entity.AppUser
import org.springframework.data.jpa.repository.JpaRepository
import java.util.UUID

interface AppUserRepository : JpaRepository<AppUser, UUID> {
    fun findByAppleSub(appleSub: String): AppUser?
}
