package com.example.expensetracker.ui.components

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.expensetracker.R
import com.example.expensetracker.model.Category

@StringRes
fun Category.labelRes(): Int = when (this) {
    Category.FOOD -> R.string.category_food
    Category.TRANSPORT -> R.string.category_transport
    Category.BILLS -> R.string.category_bills
    Category.SHOPPING -> R.string.category_shopping
    Category.HEALTH -> R.string.category_health
    Category.ENTERTAINMENT -> R.string.category_entertainment
    Category.OTHER -> R.string.category_other
}

@DrawableRes
fun Category.iconRes(): Int = when (this) {
    Category.FOOD -> R.drawable.ic_food
    Category.TRANSPORT -> R.drawable.ic_transport
    Category.BILLS -> R.drawable.ic_bills
    Category.SHOPPING -> R.drawable.ic_shopping
    Category.HEALTH -> R.drawable.ic_health
    Category.ENTERTAINMENT -> R.drawable.ic_entertainment
    Category.OTHER -> R.drawable.ic_other
}

@Composable
fun Category.accentColor(): Color {
    val dark = isSystemInDarkTheme()
    return when (this) {
        Category.FOOD -> if (dark) Color(0xFFFFB77A) else Color(0xFFB45309)
        Category.TRANSPORT -> if (dark) Color(0xFF9CC7FF) else Color(0xFF1D5FA7)
        Category.BILLS -> if (dark) Color(0xFFF5C14E) else Color(0xFF8A5A00)
        Category.SHOPPING -> if (dark) Color(0xFFD5B0FF) else Color(0xFF7A3FA0)
        Category.HEALTH -> if (dark) Color(0xFFFFB1C1) else Color(0xFFB3264A)
        Category.ENTERTAINMENT -> if (dark) Color(0xFF7EDAD1) else Color(0xFF0F766E)
        Category.OTHER -> if (dark) Color(0xFFB9C7C0) else Color(0xFF57635D)
    }
}

@Composable
fun Category.containerColor(): Color {
    val dark = isSystemInDarkTheme()
    return accentColor().copy(alpha = if (dark) 0.22f else 0.13f)
}

@Composable
fun CategoryBadge(
    category: Category,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(category.containerColor()),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(category.iconRes()),
            contentDescription = null,
            tint = category.accentColor(),
            modifier = Modifier.size(size * 0.5f),
        )
    }
}
