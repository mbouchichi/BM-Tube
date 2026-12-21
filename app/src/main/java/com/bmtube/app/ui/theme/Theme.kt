package com.bmtube.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val BmSurface = Color(0xFF16161A)
val BmSurfaceAlt = Color(0xFF27272A)
val BmRed = Color(0xFFFF2626)
val BmEmerald = Color(0xFF10B981)
val BmSky = Color(0xFF38BDF8)
val BmTextPrimary = Color(0xFFF4F4F5)
val BmTextSecondary = Color(0xFFA1A1AA)

fun accentColorFor(key: String): Color = when (key) {
    "emerald" -> BmEmerald
    "sky" -> BmSky
    else -> BmRed
}

@Composable
fun BMTubeTheme(
    amoled: Boolean = true,
    accentKey: String = "red",
    content: @Composable () -> Unit
) {
    val bg = if (amoled) Color.Black else Color(0xFF0F0F12)
    val accent = accentColorFor(accentKey)
    val scheme = darkColorScheme(
        primary = accent,
        secondary = BmEmerald,
        background = bg,
        surface = BmSurface,
        onPrimary = Color.White,
        onSecondary = Color.Black,
        onBackground = BmTextPrimary,
        onSurface = BmTextPrimary
    )
    MaterialTheme(colorScheme = scheme, content = content)
}
