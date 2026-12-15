package io.github.snehalmodi.freeview.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Ink = Color(0xFF0D1216)
private val Marigold = Color(0xFFF4B740)

private val Colors = darkColorScheme(
    primary = Marigold,
    onPrimary = Color(0xFF2A1C00),
    secondary = Marigold,
    secondaryContainer = Color(0xFF3A3016),
    onSecondaryContainer = Color(0xFFFFDF9E),
    background = Ink,
    onBackground = Color(0xFFE8ECEE),
    surface = Ink,
    onSurface = Color(0xFFE8ECEE),
    surfaceVariant = Color(0xFF1C252B),
    onSurfaceVariant = Color(0xFFA9B5BC),
    surfaceContainer = Color(0xFF131A1F),
    outline = Color(0xFF4A565E),
    outlineVariant = Color(0xFF2A343B),
    error = Color(0xFFFF8A75),
)

private val Type = Typography().run {
    copy(
        headlineMedium = headlineMedium.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
        headlineSmall = headlineSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.3).sp),
        titleMedium = titleMedium.copy(fontWeight = FontWeight.SemiBold),
    )
}

@Composable
fun FreeViewTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = Colors,
        typography = Type,
        shapes = Shapes(small = RoundedCornerShape(6.dp), medium = RoundedCornerShape(8.dp)),
        content = content,
    )
}
