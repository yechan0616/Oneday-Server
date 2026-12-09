package app.yechan.oneday.support

import app.yechan.oneday.TestcontainersConfiguration
import org.junit.jupiter.api.BeforeEach
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Import
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.web.servlet.MockMvc
import tools.jackson.databind.json.JsonMapper
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestcontainersConfiguration::class, MutableClockConfiguration::class, FakeAppleIdentityConfiguration::class)
abstract class IntegrationTest {
    @Autowired
    protected lateinit var mockMvc: MockMvc

    @Autowired
    protected lateinit var json: JsonMapper

    @Autowired
    protected lateinit var jdbc: JdbcTemplate

    @Autowired
    protected lateinit var clock: MutableClock

    @Autowired
    protected lateinit var fakeApple: FakeAppleIdentity

    @BeforeEach
    fun cleanDatabase() {
        val tables =
            jdbc.queryForList(
                """
                select quote_ident(tablename) from pg_tables
                where schemaname = current_schema() and tablename <> 'flyway_schema_history'
                """.trimIndent(),
                String::class.java,
            )
        if (tables.isNotEmpty()) jdbc.execute("truncate table ${tables.joinToString()} cascade")
        fakeApple.reset()
        clock.set(DEFAULT_NOW)
    }

    protected fun createUser(
        name: String? = "Demo",
        appleSub: String = "apple-${UUID.randomUUID()}",
    ): UUID {
        val id = UUID.randomUUID()
        jdbc.update(
            "insert into app_user (id, apple_sub, name, created_at, updated_at) values (?, ?, ?, now(), now())",
            id,
            appleSub,
            name,
        )
        return id
    }

    protected fun createCategory(
        userId: UUID,
        type: String = "EXPENSE",
        name: String? = "Category-${UUID.randomUUID().toString().take(8)}",
        key: String? = null,
        sortOrder: Int = 0,
    ): UUID {
        val id = UUID.randomUUID()
        jdbc.update(
            """
            insert into category (id, user_id, type, default_key, name, sort_order, created_at, updated_at)
            values (?, ?, ?, ?, ?, ?, now(), now())
            """.trimIndent(),
            id,
            userId,
            type,
            key,
            name,
            sortOrder,
        )
        return id
    }

    protected fun createTransaction(
        userId: UUID,
        categoryId: UUID,
        amount: Long,
        occurredAt: Instant,
        title: String? = null,
    ): UUID {
        val id = UUID.randomUUID()
        jdbc.update(
            """
            insert into transaction (id, user_id, category_id, type, amount, occurred_at, title, created_at, updated_at)
            select ?, ?, c.id, c.type, ?, ?, ?, now(), now() from category c where c.id = ?
            """.trimIndent(),
            id,
            userId,
            amount,
            java.sql.Timestamp.from(occurredAt),
            title,
            categoryId,
        )
        return id
    }

    protected fun createSubscription(
        userId: UUID,
        categoryId: UUID,
        name: String = "Netflix",
        amount: Long = 17_000,
        cycle: String = "MONTHLY",
        billingDay: Int = 9,
        startDate: LocalDate = LocalDate.of(2026, 1, 9),
        autoPay: Boolean = false,
        active: Boolean = true,
    ): UUID {
        val id = UUID.randomUUID()
        jdbc.update(
            """
            insert into subscription (id, user_id, category_id, name, amount, cycle, billing_day, start_date, auto_pay,
                                      active, created_at, updated_at)
            values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, now(), now())
            """.trimIndent(),
            id,
            userId,
            categoryId,
            name,
            amount,
            cycle,
            billingDay,
            startDate,
            autoPay,
            active,
        )
        return id
    }

    protected fun createPayment(
        subscriptionId: UUID,
        billingDate: LocalDate,
        amount: Long = 17_000,
    ): UUID {
        val id = UUID.randomUUID()
        jdbc.update(
            """
            insert into subscription_payment (id, subscription_id, billing_date, amount, created_at, updated_at)
            values (?, ?, ?, ?, now(), now())
            """.trimIndent(),
            id,
            subscriptionId,
            billingDate,
            amount,
        )
        return id
    }

    companion object {
        val DEFAULT_NOW: Instant = Instant.parse("2026-12-09T01:00:00Z")
    }
}
