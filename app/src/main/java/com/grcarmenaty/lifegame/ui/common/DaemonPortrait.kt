package com.grcarmenaty.lifegame.ui.common

import android.graphics.PathMeasure
import androidx.annotation.DrawableRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.VectorGroup
import androidx.compose.ui.graphics.vector.VectorPath
import androidx.compose.ui.graphics.vector.toPath
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.grcarmenaty.lifegame.domain.VoicePreset
import com.grcarmenaty.lifegame.ui.theme.accent
import kotlin.math.cos
import kotlin.math.sin

/** How a daemon is with the user right now, readable from its face. */
enum class Mood {
    /** Around and attentive. */
    NEAR,

    /** Its day is done and it shows: rays, and a warm ground. */
    CONTENT,

    /** Some days without company: drawn lighter and a little lower. */
    QUIET,

    /** A week or more: fainter still, never gone. */
    DISTANT,
}

/** One stroke or dot of a face, in the 48 x 48 space faces are drawn in. */
private class Mark(val path: Path, val width: Float?, val length: Float)

private const val FACE_GRID = 48f

/**
 * A daemon's face in its own colour. The artwork is line drawings, so
 * instead of tinting a picture this draws the lines: they can thin out
 * with the daemon's mood, or appear one after another when it arrives.
 *
 * [drawn] is how much of the face is on the page, 0 to 1.
 */
@Composable
fun DaemonPortrait(
    @DrawableRes face: Int,
    voice: VoicePreset,
    modifier: Modifier = Modifier,
    size: Dp = 64.dp,
    mood: Mood = Mood.NEAR,
    tint: Color = voice.accent.color,
    drawn: Float = 1f,
    contentDescription: String? = null,
) {
    val vector = ImageVector.vectorResource(face)
    val marks = remember(vector) { marksOf(vector) }
    val presence by animateFloatAsState(
        when (mood) { Mood.DISTANT -> 0.4f; Mood.QUIET -> 0.6f; else -> 1f }, tween(600), label = "presence",
    )
    val glow by animateFloatAsState(if (mood == Mood.CONTENT) 1f else 0f, tween(700), label = "glow")
    Canvas(
        modifier.size(size).then(
            if (contentDescription != null) Modifier.semantics { this.contentDescription = contentDescription }
            else Modifier
        )
    ) {
        val unit = this.size.minDimension / FACE_GRID
        if (glow > 0f) drawGlow(tint, glow, unit)
        translate(top = (1f - presence) * 5f * unit) {
            scale(unit, unit, pivot = Offset.Zero) {
                drawMarks(marks, tint.copy(alpha = tint.alpha * presence), drawn, thin = presence)
            }
        }
    }
}

/** The face drawing itself, once; [onDrawn] fires when the last line lands. */
@Composable
fun ArrivingPortrait(
    @DrawableRes face: Int,
    voice: VoicePreset,
    modifier: Modifier = Modifier,
    size: Dp = 220.dp,
    onDrawn: () -> Unit = {},
) {
    var done by rememberSaveable { mutableStateOf(false) }
    val drawn = remember { Animatable(if (done) 1f else 0f) }
    LaunchedEffect(Unit) {
        // Finishes at once when the system's animations are turned off.
        drawn.animateTo(1f, tween(2200, delayMillis = 250, easing = FastOutSlowInEasing))
        done = true
        onDrawn()
    }
    DaemonPortrait(face, voice, modifier, size, drawn = drawn.value)
}

private fun DrawScope.drawGlow(color: Color, amount: Float, unit: Float) {
    val center = Offset(size.width / 2, size.height / 2)
    drawCircle(color.copy(alpha = 0.10f * amount), radius = 22.5f * unit * (0.85f + 0.15f * amount), center = center)
    // Rays above the brow, clear of the ornaments beside the face.
    for (degrees in listOf(-128f, -109f, -90f, -71f, -52f)) {
        val angle = Math.toRadians(degrees.toDouble())
        val direction = Offset(cos(angle).toFloat(), sin(angle).toFloat())
        drawLine(
            color.copy(alpha = 0.75f * amount),
            start = center + direction * (22.6f * unit),
            end = center + direction * ((22.6f + 2.6f * amount) * unit),
            strokeWidth = 1.1f * unit,
            cap = StrokeCap.Round,
        )
    }
}

private fun DrawScope.drawMarks(marks: List<Mark>, color: Color, drawn: Float, thin: Float) {
    var left = marks.sumOf { it.length.toDouble() }.toFloat() * drawn
    for (mark in marks) {
        if (left <= 0f) return
        val part = (left / mark.length).coerceAtMost(1f)
        left -= mark.length
        if (mark.width == null) {
            drawPath(mark.path, color.copy(alpha = color.alpha * part))
        } else {
            drawPath(
                if (part >= 1f) mark.path else mark.path.upTo(part),
                color,
                style = Stroke(mark.width * (0.6f + 0.4f * thin), cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }
    }
}

private fun marksOf(vector: ImageVector): List<Mark> = buildList {
    fun walk(group: VectorGroup) {
        for (node in group) when (node) {
            is VectorGroup -> walk(node)
            is VectorPath -> {
                val path = node.pathData.toPath()
                val stroked = node.stroke != null && node.strokeLineWidth > 0f
                // Dots fade in; give them a short turn of their own.
                add(Mark(path, node.strokeLineWidth.takeIf { stroked }, if (stroked) path.length().coerceAtLeast(1f) else 4f))
            }
        }
    }
    walk(vector.root)
}

private fun Path.length(): Float {
    val measure = PathMeasure(asAndroidPath(), false)
    var total = 0f
    do total += measure.length while (measure.nextContour())
    return total
}

/** The first [part] of the path, across all its contours. */
private fun Path.upTo(part: Float): Path {
    val result = Path()
    val measure = PathMeasure(asAndroidPath(), false)
    var left = length() * part
    do {
        if (left <= 0f) break
        measure.getSegment(0f, left.coerceAtMost(measure.length), result.asAndroidPath(), true)
        left -= measure.length
    } while (measure.nextContour())
    return result
}
