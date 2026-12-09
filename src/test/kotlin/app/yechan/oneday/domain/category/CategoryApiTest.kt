package app.yechan.oneday.domain.category

import app.yechan.oneday.domain.category.service.Categories
import app.yechan.oneday.support.IntegrationTest
import app.yechan.oneday.support.asUser
import org.hamcrest.Matchers.contains
import org.hamcrest.Matchers.hasSize
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.test.web.servlet.delete
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.patch
import org.springframework.test.web.servlet.post
import java.util.UUID
import kotlin.test.assertEquals

class CategoryApiTest : IntegrationTest() {
    @Autowired
    private lateinit var categories: Categories

    @Test
    fun `기본 카테고리는 key만 있고 이름은 null이며 정해진 순서로 나온다`() {
        val userId = createUser()
        categories.createDefaults(userId)

        mockMvc.get("/api/v1/categories?type=income") { with(asUser(userId)) }.andExpect {
            status { isOk() }
            jsonPath("$[*].key") {
                value(contains("salary", "side_income", "investment", "refund", "allowance", "other_income"))
            }
            jsonPath("$[0].type") { value("income") }
            jsonPath("$[0].name") { value(null) }
            jsonPath("$[0].sortOrder") { value(0) }
        }
        mockMvc.get("/api/v1/categories") { with(asUser(userId)) }.andExpect {
            jsonPath("$", hasSize<Any>(19))
            jsonPath("$[0].key") { value("food") }
            jsonPath("$[13].key") { value("salary") }
        }
    }

    @Test
    fun `알 수 없는 종류 값은 INVALID_INPUT`() {
        val userId = createUser()

        listOf("Expense", "transfer").forEach { type ->
            mockMvc.get("/api/v1/categories?type=$type") { with(asUser(userId)) }.andExpect {
                status { isBadRequest() }
                jsonPath("$.code") { value("INVALID_INPUT") }
            }
        }
    }

    @Test
    fun `새 카테고리는 같은 종류의 맨 뒤에 붙고 이름은 앞뒤 공백을 뺀다`() {
        val userId = createUser()
        createCategory(userId, type = "EXPENSE", key = "food", name = null, sortOrder = 0)
        createCategory(userId, type = "EXPENSE", key = "coffee", name = null, sortOrder = 7)
        createCategory(userId, type = "INCOME", key = "salary", name = null, sortOrder = 20)

        val result =
            create(userId, "expense", "  Pets  ").andExpect {
                status { isCreated() }
                jsonPath("$.type") { value("expense") }
                jsonPath("$.key") { value(null) }
                jsonPath("$.name") { value("Pets") }
                jsonPath("$.sortOrder") { value(8) }
            }
        val id = json.readTree(result.andReturn().response.contentAsString)["id"].asString()

        assertEquals("/api/v1/categories/$id", result.andReturn().response.getHeader(HttpHeaders.LOCATION))
        create(userId, "income", "Bonus").andExpect { jsonPath("$.sortOrder") { value(21) } }
    }

    @Test
    fun `이름이 잘못되면 CATEGORY_NAME_INVALID, 종류가 없거나 틀리면 INVALID_INPUT`() {
        val userId = createUser()

        listOf(" ", "a".repeat(21), "Pe\tts").forEach { name ->
            create(userId, "expense", name).andExpect {
                status { isBadRequest() }
                jsonPath("$.code") { value("CATEGORY_NAME_INVALID") }
            }
        }
        listOf("""{"name":"Pets"}""", """{"type":"transfer","name":"Pets"}""").forEach { body ->
            mockMvc
                .post("/api/v1/categories") {
                    with(asUser(userId))
                    contentType = MediaType.APPLICATION_JSON
                    content = body
                }.andExpect {
                    status { isBadRequest() }
                    jsonPath("$.code") { value("INVALID_INPUT") }
                }
        }
    }

    @Test
    fun `같은 사용자와 종류 안에서 대소문자를 무시하고 이름이 겹치면 CATEGORY_NAME_TAKEN`() {
        val userId = createUser()
        val otherUser = createUser()
        create(userId, "expense", "Pets")

        create(userId, "expense", "PETS").andExpect {
            status { isConflict() }
            jsonPath("$.code") { value("CATEGORY_NAME_TAKEN") }
        }
        create(userId, "income", "Pets").andExpect { status { isCreated() } }
        create(otherUser, "expense", "Pets").andExpect { status { isCreated() } }
    }

    @Test
    fun `사용자당 100개를 넘으면 CATEGORY_LIMIT_REACHED`() {
        val userId = createUser()
        repeat(99) { createCategory(userId, name = "c$it") }

        create(userId, "expense", "Last").andExpect { status { isCreated() } }
        create(userId, "expense", "Over").andExpect {
            status { isConflict() }
            jsonPath("$.code") { value("CATEGORY_LIMIT_REACHED") }
        }
    }

    @Test
    fun `기본 카테고리 이름을 바꾸면 key는 남고 name이 생긴다`() {
        val userId = createUser()
        val id = createCategory(userId, key = "food", name = null)

        update(userId, id, """{"name":"Meals"}""").andExpect {
            status { isOk() }
            jsonPath("$.key") { value("food") }
            jsonPath("$.name") { value("Meals") }
        }
    }

    @Test
    fun `순서만 바꿀 수 있고 자기 이름의 대소문자만 바꾸는 것은 허용한다`() {
        val userId = createUser()
        val id = createCategory(userId, name = "Pets", sortOrder = 3)
        createCategory(userId, name = "Cafe")

        update(userId, id, """{"sortOrder":0}""").andExpect {
            status { isOk() }
            jsonPath("$.name") { value("Pets") }
            jsonPath("$.sortOrder") { value(0) }
        }
        update(userId, id, """{"name":"PETS"}""").andExpect { status { isOk() } }
        update(userId, id, """{"name":"cafe"}""").andExpect {
            status { isConflict() }
            jsonPath("$.code") { value("CATEGORY_NAME_TAKEN") }
        }
    }

    @Test
    fun `종류는 바꿀 수 없고 순서는 0 이상이다`() {
        val userId = createUser()
        val id = createCategory(userId)

        listOf("""{"type":"income"}""", """{"sortOrder":-1}""").forEach { body ->
            update(userId, id, body).andExpect {
                status { isBadRequest() }
                jsonPath("$.code") { value("INVALID_INPUT") }
            }
        }
    }

    @Test
    fun `카테고리를 지우면 목록에서 사라진다`() {
        val userId = createUser()
        val id = createCategory(userId)

        mockMvc.delete("/api/v1/categories/$id") { with(asUser(userId)) }.andExpect { status { isNoContent() } }

        mockMvc.get("/api/v1/categories") { with(asUser(userId)) }.andExpect { jsonPath("$", hasSize<Any>(0)) }
    }

    @Test
    fun `다른 테이블이 참조하는 카테고리는 지울 수 없어 CATEGORY_IN_USE`() {
        val userId = createUser()
        val id = createCategory(userId)
        jdbc.execute("create table category_probe_ref (category_id uuid not null references category (id))")
        try {
            jdbc.update("insert into category_probe_ref values (?)", id)

            mockMvc.delete("/api/v1/categories/$id") { with(asUser(userId)) }.andExpect {
                status { isConflict() }
                jsonPath("$.code") { value("CATEGORY_IN_USE") }
            }
            assertEquals(1, jdbc.queryForObject("select count(*) from category", Int::class.java))
        } finally {
            jdbc.execute("drop table category_probe_ref")
        }
    }

    @Test
    fun `다른 사용자의 카테고리는 바꾸거나 지울 수 없고 목록에도 없다`() {
        val owner = createUser()
        val stranger = createUser()
        val id = createCategory(owner)

        update(stranger, id, """{"name":"Mine"}""").andExpect {
            status { isNotFound() }
            jsonPath("$.code") { value("CATEGORY_NOT_FOUND") }
        }
        mockMvc.delete("/api/v1/categories/$id") { with(asUser(stranger)) }.andExpect {
            status { isNotFound() }
            jsonPath("$.code") { value("CATEGORY_NOT_FOUND") }
        }
        mockMvc.get("/api/v1/categories") { with(asUser(stranger)) }.andExpect { jsonPath("$", hasSize<Any>(0)) }
        assertEquals(1, jdbc.queryForObject("select count(*) from category", Int::class.java))
    }

    @Test
    fun `토큰 없이 카테고리 경로는 401`() {
        mockMvc.get("/api/v1/categories").andExpect { status { isUnauthorized() } }
        mockMvc.post("/api/v1/categories").andExpect { status { isUnauthorized() } }
    }

    private fun create(
        userId: UUID,
        type: String,
        name: String,
    ) = mockMvc.post("/api/v1/categories") {
        with(asUser(userId))
        contentType = MediaType.APPLICATION_JSON
        content = json.writeValueAsString(mapOf("type" to type, "name" to name))
    }

    private fun update(
        userId: UUID,
        id: UUID,
        body: String,
    ) = mockMvc.patch("/api/v1/categories/$id") {
        with(asUser(userId))
        contentType = MediaType.APPLICATION_JSON
        content = body
    }
}
