package app.yechan.oneday.domain.transaction.repository

import app.yechan.oneday.domain.category.dto.CategoryType
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import org.springframework.stereotype.Repository
import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.util.UUID

@Repository
class TransactionTotals(
    private val jdbc: NamedParameterJdbcTemplate,
) {
    class Row<K>(
        val key: K,
        val type: CategoryType,
        val amount: Long,
    )

    class Sum(
        val amount: Long,
        val count: Int,
    )

    fun byType(
        userId: UUID,
        range: OpenEndRange<Instant>,
    ): Map<CategoryType, Sum> =
        jdbc
            .query(
                "select type, sum(amount), count(*) from transaction where $IN_RANGE group by type",
                params(userId, range),
            ) { rs, _ -> CategoryType.valueOf(rs.getString(1)) to Sum(rs.getLong(2), rs.getInt(3)) }
            .toMap()

    fun byDay(
        userId: UUID,
        range: OpenEndRange<Instant>,
    ): List<Row<LocalDate>> = grouped("(occurred_at at time zone '$ZONE')::date", userId, range)

    fun byMonth(
        userId: UUID,
        range: OpenEndRange<Instant>,
    ): List<Row<LocalDate>> = grouped("date_trunc('month', occurred_at at time zone '$ZONE')::date", userId, range)

    fun byCategory(
        userId: UUID,
        range: OpenEndRange<Instant>,
        type: CategoryType,
    ): List<Pair<UUID, Long>> =
        jdbc.query(
            """
            select category_id, sum(amount) as total from transaction
            where $IN_RANGE and type = :type
            group by category_id
            order by total desc, category_id
            """.trimIndent(),
            params(userId, range).addValue("type", type.name),
        ) { rs, _ -> rs.getObject(1, UUID::class.java) to rs.getLong(2) }

    // Converting only in select/group by keeps the (user_id, occurred_at) index usable for the range.
    private fun grouped(
        bucket: String,
        userId: UUID,
        range: OpenEndRange<Instant>,
    ): List<Row<LocalDate>> =
        jdbc.query(
            "select $bucket as bucket, type, sum(amount) from transaction where $IN_RANGE group by bucket, type",
            params(userId, range),
        ) { rs, _ ->
            Row(rs.getObject(1, LocalDate::class.java), CategoryType.valueOf(rs.getString(2)), rs.getLong(3))
        }

    private fun params(
        userId: UUID,
        range: OpenEndRange<Instant>,
    ) = MapSqlParameterSource()
        .addValue("userId", userId)
        .addValue("start", OffsetDateTime.ofInstant(range.start, ZoneOffset.UTC))
        .addValue("end", OffsetDateTime.ofInstant(range.endExclusive, ZoneOffset.UTC))

    private companion object {
        const val ZONE = "Asia/Seoul"
        const val IN_RANGE = "user_id = :userId and occurred_at >= :start and occurred_at < :end"
    }
}
