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

    companion object {
        val DEFAULT_NOW: Instant = Instant.parse("2026-12-09T01:00:00Z")
    }
}
