package com.bmtube.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Palette fidèle à YouTube Music Android
val BmBg = Color(0xFF030303)
val BmNavBg = Color(0xFF212121)
val BmSurface = Color(0xFF18181A)
val BmSurfaceAlt = Color(0xFF27272A)
val BmPillBg = Color(0x1FFFFFFF)
val BmPillBorder = Color(0x28FFFFFF)
val BmRed = Color(0xFFFF0033)
val BmEmerald = Color(0xFF10B981)
val BmSky = Color(0xFF38BDF8)
val BmTextPrimary = Color(0xFFFFFFFF)
val BmTextSecondary = Color(0xFFAAAAAA)
val BmDivider = Color(0x1AFFFFFF)

fun accentColorFor(key: String): Color = when (key) {
    "emerald" -> BmEmerald
    "sky" -> BmSky
    else -> BmRed
}

fun ambientColorForChip(chip: String): Color = when (chip) {
    "Énergie", "Sport", "Fête" -> Color(0xFF3D161C)
    "Bonne humeur" -> Color(0xFF3A2A14)
    "Détente", "Sommeil" -> Color(0xFF13262E)
    "Concentration" -> Color(0xFF18223A)
    "Romance", "Triste" -> Color(0xFF2E1832)
    "Podcasts" -> Color(0xFF1E2923)
    "Concerts" -> Color(0xFF321D14)
    "Tendances Maroc" -> Color(0xFF38161A)
    else -> Color(0xFF261722)
}

@Composable
fun BMTubeTheme(
    amoled: Boolean = true,
    accentKey: String = "red",
    content: @Composable () -> Unit
) {
    val bg = if (amoled) BmBg else Color(0xFF0D0D0F)
    val accent = accentColorFor(accentKey)
    val scheme = darkColorScheme(
        primary = accent,
        secondary = BmEmerald,
        background = bg,
        surface = BmSurface,
        surfaceVariant = BmSurfaceAlt,
        onPrimary = Color.White,
        onSecondary = Color.Black,
        onBackground = BmTextPrimary,
        onSurface = BmTextPrimary,
        onSurfaceVariant = BmTextSecondary
    )
    MaterialTheme(colorScheme = scheme, content = content)
}
