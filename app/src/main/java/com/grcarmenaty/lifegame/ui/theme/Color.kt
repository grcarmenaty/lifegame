package com.grcarmenaty.lifegame.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import com.grcarmenaty.lifegame.domain.VoicePreset

/*
 * Parchment by day, ink by night. Every role is set explicitly: any role
 * left out falls back to Material's baseline purple, which is how the
 * banner and dialogs used to end up lavender. `PaletteTest` guards it.
 */

internal val LightColors = lightColorScheme(
    primary = Color(0xFF1A1A24),
    onPrimary = Color(0xFFF9F2D8),
    primaryContainer = Color(0xFFF3E3A9),
    onPrimaryContainer = Color(0xFF1A1A24),
    inversePrimary = Color(0xFFE8D9A6),
    secondary = Color(0xFFA33A1E),
    onSecondary = Color(0xFFFDF6E2),
    secondaryContainer = Color(0xFFF1D9B8),
    onSecondaryContainer = Color(0xFF3B1508),
    tertiary = Color(0xFF2C6344),
    onTertiary = Color(0xFFFDF6E2),
    tertiaryContainer = Color(0xFFD6E2BE),
    onTertiaryContainer = Color(0xFF10301E),
    background = Color(0xFFE8D9A6),
    onBackground = Color(0xFF1A1A24),
    surface = Color(0xFFF9F2D8),
    onSurface = Color(0xFF1A1A24),
    surfaceVariant = Color(0xFFD9C88F),
    onSurfaceVariant = Color(0xFF4D4735),
    surfaceTint = Color(0xFFF9F2D8),
    surfaceBright = Color(0xFFFDF8E6),
    surfaceDim = Color(0xFFDDCD98),
    surfaceContainerLowest = Color(0xFFFDF8E6),
    surfaceContainerLow = Color(0xFFF9F2D8),
    surfaceContainer = Color(0xFFF6EDCB),
    surfaceContainerHigh = Color(0xFFF6EDCB),
    surfaceContainerHighest = Color(0xFFEFE3B8),
    inverseSurface = Color(0xFF1A1A24),
    inverseOnSurface = Color(0xFFF3E8C4),
    outline = Color(0xFF7A6B40),
    outlineVariant = Color(0xFFB9A76C),
    error = Color(0xFF8F2A2A),
    onError = Color(0xFFFDF6E2),
    errorContainer = Color(0xFFF0CDB8),
    onErrorContainer = Color(0xFF4A1010),
    scrim = Color(0xFF000000),
)

internal val DarkColors = darkColorScheme(
    primary = Color(0xFFE8D9A6),
    onPrimary = Color(0xFF1A1A24),
    primaryContainer = Color(0xFF3D3A35),
    onPrimaryContainer = Color(0xFFF7EDC8),
    inversePrimary = Color(0xFF1A1A24),
    secondary = Color(0xFFF0906F),
    onSecondary = Color(0xFF2A0F06),
    secondaryContainer = Color(0xFF4A3330),
    onSecondaryContainer = Color(0xFFFBDCCB),
    tertiary = Color(0xFF8FC3A2),
    onTertiary = Color(0xFF0C2517),
    tertiaryContainer = Color(0xFF1F4A33),
    onTertiaryContainer = Color(0xFFD5E9D5),
    background = Color(0xFF1A1A24),
    onBackground = Color(0xFFEEE2B8),
    surface = Color(0xFF282833),
    onSurface = Color(0xFFEEE2B8),
    surfaceVariant = Color(0xFF3A3A46),
    onSurfaceVariant = Color(0xFFBEB189),
    surfaceTint = Color(0xFF282833),
    surfaceBright = Color(0xFF3A3A46),
    surfaceDim = Color(0xFF14141C),
    surfaceContainerLowest = Color(0xFF14141C),
    surfaceContainerLow = Color(0xFF22222D),
    surfaceContainer = Color(0xFF282833),
    surfaceContainerHigh = Color(0xFF30303D),
    surfaceContainerHighest = Color(0xFF3A3A46),
    inverseSurface = Color(0xFFF3E8C4),
    inverseOnSurface = Color(0xFF1A1A24),
    outline = Color(0xFF8C8262),
    outlineVariant = Color(0xFF55513F),
    error = Color(0xFFF2A08E),
    onError = Color(0xFF3A0E08),
    errorContainer = Color(0xFF5A2A24),
    onErrorContainer = Color(0xFFFBDCCB),
    scrim = Color(0xFF000000),
)

/** One daemon's colour: face, controls and progress on its own block. */
data class DaemonAccent(val color: Color, val onColor: Color)

/**
 * Each voice owns a colour, so a pantheon reads as several people
 * rather than one list. All pass 4.5:1 on cards and on the background.
 */
internal fun accentFor(voice: VoicePreset, dark: Boolean): DaemonAccent {
    val color = when (voice) {
        VoicePreset.ORACLE -> if (dark) 0xFFB9AEF0 else 0xFF4B3F8F
        VoicePreset.DRILL_SERGEANT -> if (dark) 0xFFF0906F else 0xFF93331A
        VoicePreset.GENTLE_MENTOR -> if (dark) 0xFFEBA3BC else 0xFF863856
        VoicePreset.TRICKSTER -> if (dark) 0xFF7CCBD1 else 0xFF0C5B63
        VoicePreset.STOIC -> if (dark) 0xFFB4BFCA else 0xFF46515C
        VoicePreset.CHEERLEADER -> if (dark) 0xFFF3BE5A else 0xFF7C4600
        VoicePreset.POET -> if (dark) 0xFF9CBDF0 else 0xFF2A4F86
        VoicePreset.THERAPIST -> if (dark) 0xFFC2CB82 else 0xFF4F581B
        VoicePreset.COACH -> if (dark) 0xFFE59AA2 else 0xFF7A2E3A
        VoicePreset.HERMIT -> if (dark) 0xFF8FC3A2 else 0xFF2C6344
    }
    return DaemonAccent(Color(color), if (dark) Color(0xFF1A1A24) else Color(0xFFFDF6E2))
}
