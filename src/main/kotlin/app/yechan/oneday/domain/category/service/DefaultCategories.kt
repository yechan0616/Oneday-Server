package app.yechan.oneday.domain.category.service

import app.yechan.oneday.domain.category.entity.CategoryType

// The app translates these keys; keep them in sync with the client's category name dictionary.
object DefaultCategories {
    val keys: Map<CategoryType, List<String>> =
        mapOf(
            CategoryType.EXPENSE to
                listOf(
                    "food",
                    "coffee",
                    "convenience_store",
                    "transport",
                    "housing",
                    "phone_internet",
                    "shopping",
                    "household",
                    "subscriptions",
                    "health",
                    "education",
                    "leisure",
                    "other_expense",
                ),
            CategoryType.INCOME to listOf("salary", "side_income", "investment", "refund", "allowance", "other_income"),
        )
}
