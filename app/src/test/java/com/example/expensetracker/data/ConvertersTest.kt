package com.example.expensetracker.data

import com.example.expensetracker.model.Category
import org.junit.Assert.assertEquals
import org.junit.Test

class ConvertersTest {

    private val converters = Converters()

    @Test
    fun `category names round-trip through the database converter`() {
        Category.entries.forEach { category ->
            assertEquals(category.name, converters.categoryToString(category))
            assertEquals(category, converters.stringToCategory(category.name))
        }
    }

    @Test
    fun `unknown stored category falls back to Other`() {
        assertEquals(Category.OTHER, converters.stringToCategory("NOT_A_CATEGORY"))
        assertEquals(Category.OTHER, converters.stringToCategory(""))
        assertEquals(Category.OTHER, converters.stringToCategory("food"))
    }
}
