package com.grcarmenaty.lifegame.ui.common

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.grcarmenaty.lifegame.domain.VoicePreset
import com.grcarmenaty.lifegame.ui.theme.accent

/** A daemon's face, always in its own colour. */
@Composable
fun DaemonPortrait(
    @DrawableRes face: Int,
    voice: VoicePreset,
    modifier: Modifier = Modifier,
    size: Dp = 64.dp,
    tint: Color = voice.accent.color,
    contentDescription: String? = null,
) {
    Icon(
        painter = painterResource(face),
        contentDescription = contentDescription,
        tint = tint,
        modifier = modifier.size(size),
    )
}
