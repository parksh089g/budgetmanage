package com.parksh.budgetmanage.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

data class CategoryStyle(val emoji: String, val color: Color)

fun categoryStyle(category: String): CategoryStyle = when (category) {
    "식비" -> CategoryStyle("🍚", Color(0xFFFFA94D))
    "카페" -> CategoryStyle("☕", Color(0xFFB08968))
    "편의점" -> CategoryStyle("🏪", Color(0xFF38C3B0))
    "마트" -> CategoryStyle("🛒", Color(0xFF69DB7C))
    "배달" -> CategoryStyle("🛵", Color(0xFFFF8787))
    "교통" -> CategoryStyle("🚌", Color(0xFF4DABF7))
    "쇼핑" -> CategoryStyle("🛍️", Color(0xFFDA77F2))
    "생활" -> CategoryStyle("🏠", Color(0xFF94A3B8))
    "의료" -> CategoryStyle("💊", Color(0xFFFF6B6B))
    "문화" -> CategoryStyle("🎬", Color(0xFF9775FA))
    "통신" -> CategoryStyle("📱", Color(0xFF3BC9DB))
    "보험" -> CategoryStyle("🛡️", Color(0xFF748FFC))
    "저축" -> CategoryStyle("🐷", Color(0xFFF783AC))
    "정기출금" -> CategoryStyle("🔁", Color(0xFFADB5BD))
    "페이충전" -> CategoryStyle("💳", Color(0xFFFCC419))
    "이체" -> CategoryStyle("💸", Color(0xFF66D9E8))
    "급여" -> CategoryStyle("💰", Color(0xFF51CF66))
    "용돈" -> CategoryStyle("🎁", Color(0xFFFF922B))
    "이자" -> CategoryStyle("🏦", Color(0xFF339AF0))
    "환급" -> CategoryStyle("↩️", Color(0xFF20C997))
    "기타수입" -> CategoryStyle("➕", Color(0xFF94D82D))
    else -> CategoryStyle("📌", Color(0xFFADB5BD))
}

@Composable
fun CategoryIcon(category: String, modifier: Modifier = Modifier, size: Dp = 42.dp) {
    val style = categoryStyle(category)
    Box(
        modifier = modifier
            .size(size)
            .background(style.color.copy(alpha = 0.22f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(style.emoji, fontSize = (size.value * 0.46f).sp)
    }
}
