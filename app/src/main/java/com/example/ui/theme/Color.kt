package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Bento Grid Theme Palette - Warm Purple / Modern Slate Accent
val BentoPurplePrimary = Color(0xFF6750A4)       // Core Bento brand purple
val BentoEmerald = Color(0xFF029855)             // Vibrant Bento green status
val BentoVaultCharcoal = Color(0xFF1C1B1F)       // High-contrast deep dark grey

// Light Mode Bento Colors
val BentoLightBg = Color(0xFFFDF8F6)             // Background warm off-white
val BentoLightSurface = Color(0xFFFFFFFF)        // Standard white cards
val BentoLightContainer = Color(0xFFF7F2FA)      // Secondary soft container
val BentoLightActiveHighlight = Color(0xFFEADDFF) // Boost / Active state light purple
val BentoLightPrimaryHighlight = Color(0xFFD0BCFF) // Main header badge highlight
val BentoBorderLight = Color(0xFFE2DFEB)         // Warm soft gray borders
val BentoTextLightPrimary = Color(0xFF1C1B1F)
val BentoTextLightSecondary = Color(0xFF6B7280)  // Slate-500 secondary

// Dark Mode Bento Colors
val BentoDarkBg = Color(0xFF0E0D14)              // Midnight deep violet/black
val BentoDarkSurface = Color(0xFF1C1A24)         // Secondary dark card container
val BentoDarkCard = Color(0xFF25232F)            // Multi-depth layout card block
val BentoDarkBorder = Color(0xFF312E3C)          // Deep grid border
val BentoTextDarkPrimary = Color(0xFFF4F3F7)
val BentoTextDarkSecondary = Color(0xFF9CA3AF)

// Compatibility/Legacy fallbacks
val SlateDarkBg = BentoDarkBg
val SlateDarkSurface = BentoDarkSurface
val SlateDarkCard = BentoDarkCard
val IndigoAccent = BentoPurplePrimary
val EmeraldAccent = BentoEmerald
val CoralAccent = Color(0xFFFB7185)
val DarkTextPrimary = BentoTextDarkPrimary
val DarkTextSecondary = BentoTextDarkSecondary
val DarkBorder = BentoDarkBorder
val SoftEmerald = Color(0xFFD1FAE5)
val SoftIndigo = Color(0xFFE0E7FF)
