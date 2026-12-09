package app.yechan.oneday.domain.user.dto

import jakarta.validation.constraints.NotNull
import jakarta.validation.constraints.Size
import java.time.Instant
import java.util.UUID

data class UserResponse(
    val id: UUID,
    val name: String?,
    val createdAt: Instant,
)

data class UpdateMeRequest(
    @field:NotNull @field:Size(max = 40) val name: String?,
)
