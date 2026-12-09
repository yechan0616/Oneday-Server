package app.yechan.oneday.domain.transaction

import app.yechan.oneday.support.IntegrationTest
import app.yechan.oneday.support.asUser
import org.hamcrest.Matchers.contains
import org.junit.jupiter.api.Test
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.test.web.servlet.ResultActionsDsl
import org.springframework.test.web.servlet.delete
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.post
import org.springframework.test.web.servlet.put
import java.time.Instant
import java.util.UUID
import kotlin.test.assertEquals

class TransactionApiTest : IntegrationTest() {
    @Test
    fun `거래를 만들면 종류는 카테고리에서 정하고 제목과 메모를 정리한다`() {
        val userId = createUser()
        val coffee = createCategory(userId, key = "coffee", name = null)

        val result =
            create(
                userId,
                body(
                    coffee,
                    4_800,
                    "2026-12-09T00:30:00Z",
                    title = "  Starbucks\u0007 Korea ",
                    memo = " Latte\n\tto go\u0000 ",
                ),
            ).andExpect {
                status { isCreated() }
                jsonPath("$.type") { value("expense") }
                jsonPath("$.amount") { value(4_800) }
                jsonPath("$.occurredAt") { value("2026-12-09T00:30:00Z") }
                jsonPath("$.title") { value("Starbucks Korea") }
                jsonPath("$.memo") { value("Latte\n\tto go") }
                jsonPath("$.category.id") { value(coffee.toString()) }
                jsonPath("$.category.key") { value("coffee") }
                jsonPath("$.category.name") { value(null) }
            }

        assertEquals("/api/v1/transactions/${id(result)}", result.andReturn().response.getHeader(HttpHeaders.LOCATION))
        create(userId, body(coffee, 1, "2026-12-09T00:30:00Z", title = "   ", memo = "")).andExpect {
            jsonPath("$.title") { value(null) }
            jsonPath("$.memo") { value(null) }
        }
    }

    @Test
    fun `금액은 1원부터 10억 원까지다`() {
        val userId = createUser()
        val category = createCategory(userId)

        listOf(1L, 1_000_000_000L).forEach { amount ->
            create(userId, body(category, amount)).andExpect { status { isCreated() } }
        }
        listOf(0L, -1L, 1_000_000_001L).forEach { amount ->
            create(userId, body(category, amount)).andExpect {
                status { isBadRequest() }
                jsonPath("$.code") { value("INVALID_INPUT") }
            }
        }
    }

    @Test
    fun `필드가 없거나 너무 길거나 type을 보내면 INVALID_INPUT`() {
        val userId = createUser()
        val category = createCategory(userId)

        listOf(
            """{"amount":100,"occurredAt":"2026-12-09T00:00:00Z"}""",
            """{"categoryId":"$category","occurredAt":"2026-12-09T00:00:00Z"}""",
            """{"categoryId":"$category","amount":100}""",
            body(category, 100, title = "a".repeat(41)),
            body(category, 100, memo = "a".repeat(501)),
            """{"categoryId":"$category","amount":100,"occurredAt":"2026-12-09T00:00:00Z","type":"income"}""",
        ).forEach { json ->
            create(userId, json).andExpect {
                status { isBadRequest() }
                jsonPath("$.code") { value("INVALID_INPUT") }
            }
        }
    }

    @Test
    fun `다른 사용자의 카테고리로는 만들 수 없다`() {
        val userId = createUser()
        val otherCategory = createCategory(createUser())

        create(userId, body(otherCategory, 100)).andExpect {
            status { isNotFound() }
            jsonPath("$.code") { value("CATEGORY_NOT_FOUND") }
        }
        assertEquals(0, jdbc.queryForObject("select count(*) from transaction", Int::class.java))
    }

    @Test
    fun `같은 멱등 키와 같은 내용은 처음 거래를 200으로 돌려준다`() {
        val userId = createUser()
        val category = createCategory(userId)
        val first =
            create(
                userId,
                body(category, 100, title = "GS25"),
                key = "key-1",
            ).andExpect { status { isCreated() } }

        create(userId, body(category, 100, title = " GS25 "), key = "key-1").andExpect {
            status { isOk() }
            jsonPath("$.id") { value(id(first)) }
        }
        assertEquals(1, jdbc.queryForObject("select count(*) from transaction", Int::class.java))
    }

    @Test
    fun `같은 멱등 키에 다른 내용이면 TRANSACTION_IDEMPOTENCY_MISMATCH`() {
        val userId = createUser()
        val category = createCategory(userId)
        create(userId, body(category, 100), key = "key-1")

        create(userId, body(category, 200), key = "key-1").andExpect {
            status { isUnprocessableContent() }
            jsonPath("$.code") { value("TRANSACTION_IDEMPOTENCY_MISMATCH") }
        }
    }

    @Test
    fun `멱등 키는 사용자마다 따로이고 형식이 틀리면 INVALID_INPUT`() {
        val userId = createUser()
        val otherUser = createUser()
        create(userId, body(createCategory(userId), 100), key = "key-1")

        create(otherUser, body(createCategory(otherUser), 100), key = "key-1").andExpect { status { isCreated() } }
        listOf("has space", "a".repeat(65), "한글").forEach { key ->
            create(userId, body(createCategory(userId), 100), key = key).andExpect {
                status { isBadRequest() }
                jsonPath("$.code") { value("INVALID_INPUT") }
            }
        }
    }

    @Test
    fun `목록은 서울 날짜 기준으로 고르고 최신순이다`() {
        val userId = createUser()
        val category = createCategory(userId)
        createTransaction(userId, category, 1, Instant.parse("2026-12-08T14:59:59Z"), title = "before")
        createTransaction(userId, category, 2, Instant.parse("2026-12-08T15:00:00Z"), title = "first")
        createTransaction(userId, category, 3, Instant.parse("2026-12-09T14:59:59Z"), title = "last")
        createTransaction(userId, category, 4, Instant.parse("2026-12-09T15:00:00Z"), title = "after")

        list(userId, "from=2026-12-09&to=2026-12-09").andExpect {
            status { isOk() }
            jsonPath("$.items[*].title") { value(contains("last", "first")) }
            jsonPath("$.totalItems") { value(2) }
        }
    }

    @Test
    fun `같은 시각이면 id가 큰 것이 먼저이고 페이지로 나눈다`() {
        val userId = createUser()
        val category = createCategory(userId)
        val ids =
            (1..3)
                .map { createTransaction(userId, category, it.toLong(), DEFAULT_NOW) }
                .sortedByDescending { it.toString() }

        list(userId, "from=2026-12-09&to=2026-12-09&size=2").andExpect {
            jsonPath("$.items[*].id") { value(contains(ids[0].toString(), ids[1].toString())) }
            jsonPath("$.page") { value(0) }
            jsonPath("$.size") { value(2) }
            jsonPath("$.totalItems") { value(3) }
            jsonPath("$.totalPages") { value(2) }
        }
        list(userId, "from=2026-12-09&to=2026-12-09&size=2&page=1").andExpect {
            jsonPath("$.items[*].id") { value(contains(ids[2].toString())) }
        }
    }

    @Test
    fun `카테고리와 종류로 거른다`() {
        val userId = createUser()
        val food = createCategory(userId, name = "Food")
        val coffee = createCategory(userId, name = "Coffee")
        val salary = createCategory(userId, type = "INCOME", name = "Salary")
        createTransaction(userId, food, 100, DEFAULT_NOW, title = "food")
        createTransaction(userId, coffee, 200, DEFAULT_NOW, title = "coffee")
        createTransaction(userId, salary, 300, DEFAULT_NOW, title = "salary")

        list(userId, "from=2026-12-09&to=2026-12-09&categoryId=$coffee").andExpect {
            jsonPath("$.items[*].title") { value(contains("coffee")) }
        }
        list(userId, "from=2026-12-09&to=2026-12-09&type=income").andExpect {
            jsonPath("$.items[*].title") { value(contains("salary")) }
            jsonPath("$.items[0].type") { value("income") }
        }
    }

    @Test
    fun `기간은 시작이 끝보다 늦거나 366일을 넘으면 TRANSACTION_RANGE_INVALID`() {
        val userId = createUser()

        list(userId, "from=2028-01-01&to=2028-12-31").andExpect { status { isOk() } }
        listOf("from=2026-12-10&to=2026-12-09", "from=2028-01-01&to=2029-01-01").forEach { query ->
            list(userId, query).andExpect {
                status { isBadRequest() }
                jsonPath("$.code") { value("TRANSACTION_RANGE_INVALID") }
            }
        }
    }

    @Test
    fun `기간이 없거나 페이지 크기가 100을 넘으면 INVALID_INPUT`() {
        val userId = createUser()

        listOf("to=2026-12-09", "from=2026-12-09", "from=2026-12-09&to=2026-12-09&size=101", "from=2026-12&to=2026-12")
            .forEach { query ->
                list(userId, query).andExpect {
                    status { isBadRequest() }
                    jsonPath("$.code") { value("INVALID_INPUT") }
                }
            }
    }

    @Test
    fun `거래를 전체 수정하면 카테고리에 따라 종류가 바뀌고 빠진 선택 필드는 null이 된다`() {
        val userId = createUser()
        val food = createCategory(userId)
        val refund = createCategory(userId, type = "INCOME", key = "refund", name = null)
        val id = id(create(userId, body(food, 100, title = "Subway", memo = "lunch")))

        rewrite(userId, id, body(refund, 300, "2026-12-08T10:00:00Z")).andExpect {
            status { isOk() }
            jsonPath("$.type") { value("income") }
            jsonPath("$.amount") { value(300) }
            jsonPath("$.title") { value(null) }
            jsonPath("$.memo") { value(null) }
            jsonPath("$.category.key") { value("refund") }
        }
        mockMvc.get("/api/v1/transactions/$id") { with(asUser(userId)) }.andExpect {
            jsonPath("$.occurredAt") { value("2026-12-08T10:00:00Z") }
        }
    }

    @Test
    fun `거래를 지우면 다시 찾을 수 없다`() {
        val userId = createUser()
        val id = createTransaction(userId, createCategory(userId), 100, DEFAULT_NOW)

        mockMvc.delete("/api/v1/transactions/$id") { with(asUser(userId)) }.andExpect { status { isNoContent() } }

        mockMvc.get("/api/v1/transactions/$id") { with(asUser(userId)) }.andExpect {
            status { isNotFound() }
            jsonPath("$.code") { value("TRANSACTION_NOT_FOUND") }
        }
    }

    @Test
    fun `다른 사용자의 거래는 읽기, 수정, 삭제, 목록 모두 없는 것과 같다`() {
        val owner = createUser()
        val category = createCategory(owner)
        val id = createTransaction(owner, category, 100, DEFAULT_NOW).toString()
        val stranger = createUser()
        val strangerCategory = createCategory(stranger)

        listOf(
            mockMvc.get("/api/v1/transactions/$id") { with(asUser(stranger)) },
            rewrite(stranger, id, body(strangerCategory, 1)),
            mockMvc.delete("/api/v1/transactions/$id") { with(asUser(stranger)) },
        ).forEach {
            it.andExpect {
                status { isNotFound() }
                jsonPath("$.code") { value("TRANSACTION_NOT_FOUND") }
            }
        }
        list(stranger, "from=2026-12-09&to=2026-12-09").andExpect { jsonPath("$.totalItems") { value(0) } }
        assertEquals(100, jdbc.queryForObject("select amount from transaction", Long::class.java))
    }

    @Test
    fun `토큰 없이 거래 경로는 401`() {
        mockMvc.get("/api/v1/transactions?from=2026-12-09&to=2026-12-09").andExpect { status { isUnauthorized() } }
        mockMvc.post("/api/v1/transactions").andExpect { status { isUnauthorized() } }
    }

    private fun body(
        categoryId: UUID,
        amount: Long,
        occurredAt: String = "2026-12-09T01:00:00Z",
        title: String? = null,
        memo: String? = null,
    ): String =
        json.writeValueAsString(
            mapOf(
                "categoryId" to categoryId,
                "amount" to amount,
                "occurredAt" to occurredAt,
                "title" to title,
                "memo" to memo,
            ),
        )

    private fun create(
        userId: UUID,
        body: String,
        key: String? = null,
    ) = mockMvc.post("/api/v1/transactions") {
        with(asUser(userId))
        key?.let { header("Idempotency-Key", it) }
        contentType = MediaType.APPLICATION_JSON
        content = body
    }

    private fun rewrite(
        userId: UUID,
        id: String,
        body: String,
    ) = mockMvc.put("/api/v1/transactions/$id") {
        with(asUser(userId))
        contentType = MediaType.APPLICATION_JSON
        content = body
    }

    private fun list(
        userId: UUID,
        query: String,
    ) = mockMvc.get("/api/v1/transactions?$query") { with(asUser(userId)) }

    private fun id(result: ResultActionsDsl): String =
        json.readTree(result.andReturn().response.contentAsString)["id"].asString()
}
