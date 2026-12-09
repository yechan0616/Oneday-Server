package app.yechan.oneday.domain.category.dto

import com.fasterxml.jackson.annotation.JsonValue

enum class CategoryType {
    EXPENSE,
    INCOME,
    ;

    @JsonValue
    fun json(): String = name.lowercase()
}
