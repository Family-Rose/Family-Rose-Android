package ir.familyrose.app.ui

import androidx.compose.ui.graphics.Color

object AppColors {
    val Bg = Color(0xFF121316)
    val Card = Color(0xFF181A1F)
    val Soft = Color(0xFF21242B)
    val Border = Color(0xFF2B2E36)
    val Rose = Color(0xFFD88C9A)
    val Green = Color(0xFF4ADE80)
    val Amber = Color(0xFFFBBF24)
    val Red = Color(0xFFF87171)
    val Sky = Color(0xFF60A5FA)
    val Text = Color(0xFFF3F4F6)
    val Muted = Color(0xFF9CA3AF)
}

val EventColorSwatches = listOf(
    "#D88C9A", // Dusty Rose
    "#F59E0B", // Gold
    "#10B981", // Emerald
    "#3B82F6", // Blue
    "#A855F7", // Purple
    "#EC4899", // Pink
    "#EF4444", // Crimson
    "#14B8A6"  // Teal
)

fun parseHexColor(hex: String, fallback: Color = AppColors.Rose): Color {
    return runCatching {
        Color(android.graphics.Color.parseColor(hex))
    }.getOrDefault(fallback)
}
