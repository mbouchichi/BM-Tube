package com.bmtube.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val BmBackground = Color(0xFF0F0F12)
val BmSurface = Color(0xFF18181B)
val BmSurfaceAlt = Color(0xFF27272A)
val BmRed = Color(0xFFFF2626)
val BmEmerald = Color(0xFF10B981)
val BmSky = Color(0xFF38BDF8)
val BmTextPrimary = Color(0xFFF4F4F5)
val BmTextSecondary = Color(0xFFA1A1AA)

private val BmDarkColors = darkColorScheme(
    primary = BmRed,
    secondary = BmEmerald,
    background = BmBackground,
    surface = BmSurface,
    onPrimary = Color.White,
    onSecondary = Color.Black,
    onBackground = BmTextPrimary,
    onSurface = BmTextPrimary
)

@Composable
fun BMTubeTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = BmDarkColors,
        content = content
    )
}
