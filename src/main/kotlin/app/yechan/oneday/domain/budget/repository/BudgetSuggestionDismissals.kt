package app.yechan.oneday.domain.budget.repository

import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import java.sql.Timestamp
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

@Repository
class BudgetSuggestionDismissals(
    private val jdbc: JdbcTemplate,
) {
    fun isDismissed(
        userId: UUID,
        month: LocalDate,
    ): Boolean =
        jdbc.queryForObject(
            "select exists(select 1 from budget_suggestion_dismissal where user_id = ? and month = ?)",
            Boolean::class.java,
            userId,
            month,
        ) == true

    fun dismiss(
        id: UUID,
        userId: UUID,
        month: LocalDate,
        now: Instant,
    ) {
        jdbc.update(
            """
            insert into budget_suggestion_dismissal (id, user_id, month, created_at, updated_at)
            values (?, ?, ?, ?, ?)
            on conflict (user_id, month) do nothing
            """.trimIndent(),
            id,
            userId,
            month,
            Timestamp.from(now),
            Timestamp.from(now),
        )
    }
}
