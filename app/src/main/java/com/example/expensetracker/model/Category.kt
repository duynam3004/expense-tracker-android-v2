package com.example.expensetracker.model

/**
 * Fixed set of expense categories for the first version of the app.
 * The enum name is the value persisted in the database, so display names live in the UI layer.
 */
enum class Category {
    FOOD,
    TRANSPORT,
    BILLS,
    SHOPPING,
    HEALTH,
    ENTERTAINMENT,
    OTHER,
}
