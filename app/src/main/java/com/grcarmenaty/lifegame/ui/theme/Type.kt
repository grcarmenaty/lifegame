package com.grcarmenaty.lifegame.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.grcarmenaty.lifegame.R

/** Grenze: names, headings and everything a daemon says. */
val Grenze = FontFamily(
    Font(R.font.grenze_medium, FontWeight.Medium),
    Font(R.font.grenze_medium_italic, FontWeight.Medium, FontStyle.Italic),
    Font(R.font.grenze_semibold, FontWeight.SemiBold),
)

/** Alegreya Sans: everything the app says. */
val AlegreyaSans = FontFamily(
    Font(R.font.alegreya_sans_regular, FontWeight.Normal),
    Font(R.font.alegreya_sans_regular_italic, FontWeight.Normal, FontStyle.Italic),
    Font(R.font.alegreya_sans_medium, FontWeight.Medium),
    Font(R.font.alegreya_sans_bold, FontWeight.Bold),
)

private fun voice(size: Int, line: Int, weight: FontWeight = FontWeight.SemiBold) =
    TextStyle(fontFamily = Grenze, fontWeight = weight, fontSize = size.sp, lineHeight = line.sp)

private fun plain(size: Int, line: Int, weight: FontWeight = FontWeight.Normal) =
    TextStyle(fontFamily = AlegreyaSans, fontWeight = weight, fontSize = size.sp, lineHeight = line.sp)

// Alegreya Sans has a small x-height, hence sizes a step above Material's.
val LifegameTypography = Typography(
    displayLarge = voice(48, 52),
    displayMedium = voice(38, 42),
    displaySmall = voice(32, 36),
    headlineLarge = voice(30, 34),
    headlineMedium = voice(26, 30),
    headlineSmall = voice(23, 27),
    titleLarge = voice(26, 30),
    titleMedium = plain(18, 24, FontWeight.Bold),
    titleSmall = plain(16, 22, FontWeight.Bold),
    bodyLarge = plain(18, 25),
    bodyMedium = plain(16, 22),
    bodySmall = plain(15, 20),
    labelLarge = plain(16, 20, FontWeight.Medium),
    labelMedium = plain(15, 19, FontWeight.Medium),
    labelSmall = plain(14, 18, FontWeight.Medium),
)

/** A daemon speaking. */
val SpeechStyle = voice(22, 27, FontWeight.Medium)
