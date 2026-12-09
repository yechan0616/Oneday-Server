package app.yechan.oneday.domain.user.service

import app.yechan.oneday.domain.user.dto.UserResponse
import app.yechan.oneday.domain.user.entity.AppUser
import app.yechan.oneday.domain.user.entity.UserName
import app.yechan.oneday.domain.user.exception.UserErrorCode
import app.yechan.oneday.domain.user.repository.AppUserRepository
import app.yechan.oneday.global.error.BusinessException
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

@Service
class Users(
    private val users: AppUserRepository,
) {
    @Transactional(readOnly = true)
    fun findByAppleSub(appleSub: String): UserResponse? = users.findByAppleSub(appleSub)?.toResponse()

    @Transactional
    fun register(
        appleSub: String,
        name: String?,
    ): UserResponse = users.saveAndFlush(AppUser(appleSub, name?.let(UserName::lenient))).toResponse()

    @Transactional(readOnly = true)
    fun get(id: UUID): UserResponse = require(id).toResponse()

    @Transactional
    fun rename(
        id: UUID,
        name: String,
    ): UserResponse {
        val user = require(id)
        user.rename(UserName.parse(name) ?: throw BusinessException(UserErrorCode.USER_NAME_INVALID))
        return user.toResponse()
    }

    // Everything the user owns goes with the row (on delete cascade).
    @Transactional
    fun delete(id: UUID) {
        users.delete(require(id))
    }

    private fun require(id: UUID): AppUser =
        users.findById(id).orElse(null) ?: throw BusinessException(UserErrorCode.USER_NOT_FOUND)

    private fun AppUser.toResponse() = UserResponse(id, name, checkNotNull(createdAt))
}
