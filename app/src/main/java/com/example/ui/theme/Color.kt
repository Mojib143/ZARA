package com.example.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// ZARA Brand Palette: Premium Purple, Electric Blue & Rose Pink
val ZaraPurple = Color(0xFF6C2BD9)
val ZaraPurpleLight = Color(0xFFA78BFA)
val ZaraPurpleDeep = Color(0xFF4C1D95)
val ZaraBlue = Color(0xFF2563EB)
val ZaraBlueLight = Color(0xFF60A5FA)
val ZaraPink = Color(0xFFEC4899)
val ZaraPinkLight = Color(0xFFF472B6)

// Light Mode Surfaces & Ink
val LightBackground = Color(0xFFFFFFFF)
val LightSurface = Color(0xFFF6F5FA)
val LightSurfaceVariant = Color(0xFFECE9F6)
val LightSurfaceContainerHigh = Color(0xFFE3DFF1)
val LightOnBackground = Color(0xFF141124)
val LightOnSurface = Color(0xFF1B1730)
val LightOnSurfaceVariant = Color(0xFF5D5775)
val LightOutline = Color(0xFFD2CCE6)

// Dark Mode Surfaces & Ink
val DarkBackground = Color(0xFF09080F)
val DarkSurface = Color(0xFF14121E)
val DarkSurfaceVariant = Color(0xFF1E1B2E)
val DarkSurfaceContainerHigh = Color(0xFF29253D)
val DarkOnBackground = Color(0xFFF8F7FC)
val DarkOnSurface = Color(0xFFF1EFF9)
val DarkOnSurfaceVariant = Color(0xFFB4AECB)
val DarkOutline = Color(0xFF393452)

// Semantic Accents
val ZaraSuccess = Color(0xFF10B981)
val ZaraWarning = Color(0xFFF59E0B)
val ZaraError = Color(0xFFEF4444)
val ZaraDarkError = Color(0xFFF87171)

// Brand Gradients
val ZaraBrandGradient = Brush.linearGradient(
    colors = listOf(ZaraPurple, ZaraBlue, ZaraPink)
)

val ZaraStoryRingGradient = Brush.sweepGradient(
    colors = listOf(ZaraPink, ZaraPurple, ZaraBlue, ZaraPink)
)
