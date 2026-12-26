package com.example.expensetracker.data

import androidx.room.TypeConverter
import com.example.expensetracker.model.Category

class Converters {
    @TypeConverter
    fun categoryToString(category: Category): String = category.name

    @TypeConverter
    fun stringToCategory(value: String): Category =
        Category.entries.firstOrNull { it.name == value } ?: Category.OTHER
}
