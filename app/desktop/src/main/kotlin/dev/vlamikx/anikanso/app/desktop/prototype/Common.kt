// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

// PROTOTYPE (wayfinder ticket 13, Design language). Throwaway.

package dev.vlamikx.anikanso.app.desktop.prototype

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import coil3.compose.AsyncImage
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

/** A cover or a person's image: the cover colour first, as the live app shows while the picture loads. */
@Composable
fun Cover(url: String?, color: Color?, shape: Shape, modifier: Modifier = Modifier) {
    Box(
        modifier
            .clip(shape)
            .background(color?.copy(alpha = 0.55f) ?: MaterialTheme.colorScheme.surfaceVariant),
    ) {
        if (url != null) {
            AsyncImage(
                model = url,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize(),
            )
        }
    }
}

// --- Words -------------------------------------------------------------------------------------------------------

fun formatLabel(format: String?): String = when (format) {
    "TV" -> "TV"
    "TV_SHORT" -> "TV short"
    "MOVIE" -> "Movie"
    "SPECIAL" -> "Special"
    "OVA" -> "OVA"
    "ONA" -> "ONA"
    "MUSIC" -> "Music"
    "MANGA" -> "Manga"
    "NOVEL" -> "Light novel"
    "ONE_SHOT" -> "One-shot"
    else -> format?.lowercase()?.replaceFirstChar { it.uppercase() } ?: "—"
}

fun mediaStatusLabel(status: String?): String = when (status) {
    "RELEASING" -> "Airing"
    "FINISHED" -> "Finished"
    "NOT_YET_RELEASED" -> "Not yet aired"
    "CANCELLED" -> "Cancelled"
    "HIATUS" -> "On hiatus"
    else -> "—"
}

fun Media.releasingLabel(): String = when {
    status == "RELEASING" && type == MediaType.Manga -> "Releasing"
    else -> mediaStatusLabel(status)
}

fun EntryStatus.label(type: MediaType): String = when (this) {
    EntryStatus.Current -> if (type == MediaType.Anime) "Watching" else "Reading"
    EntryStatus.Repeating -> if (type == MediaType.Anime) "Rewatching" else "Rereading"
    EntryStatus.Planning -> "Planning"
    EntryStatus.Completed -> "Completed"
    EntryStatus.Paused -> "Paused"
    EntryStatus.Dropped -> "Dropped"
}

/** "Ep 5 / 12", "Ch 34 / 120", "Ch 34". */
fun Entry.progressText(): String {
    val unit = if (media.type == MediaType.Anime) "Ep" else "Ch"
    return media.total?.let { "$unit $progress / $it" } ?: "$unit $progress"
}

/** "5 / 12" or "34". */
fun Entry.progressShort(): String = media.total?.let { "$progress / $it" } ?: "$progress"

/** "12 episodes", "97 chapters", "Airing" when unknown. */
fun Media.lengthText(): String? = when (type) {
    MediaType.Anime -> episodes?.let { if (it == 1) "1 episode" else "$it episodes" }
    MediaType.Manga -> chapters?.let { if (it == 1) "1 chapter" else "$it chapters" }
}

/** "TV · 12 episodes · Airing" */
fun Media.metaLine(): String = listOfNotNull(formatLabel(format), lengthText(), releasingLabel()).joinToString(" · ")

fun scoreText(score: Double): String = if (score % 1.0 == 0.0) "${score.toInt()}" else "$score"

/** "2d 4h", "5h 12m", "42m". */
fun countdown(seconds: Long): String {
    val s = seconds.coerceAtLeast(0)
    val d = s / 86_400
    val h = (s % 86_400) / 3_600
    val m = (s % 3_600) / 60
    return when {
        d > 0 -> "${d}d ${h}h"
        h > 0 -> "${h}h ${m}m"
        else -> "${m}m"
    }
}

/** "Ep 7 in 2d 4h" for an airing anime. */
fun Media.nextAiringText(): String? {
    val ep = nextEpisode ?: return null
    val at = airingAt ?: return null
    return "Ep $ep in ${countdown(at - nowSeconds())}"
}

fun clockTime(epochSeconds: Long): String =
    DateTimeFormatter.ofPattern("HH:mm").format(Instant.ofEpochSecond(epochSeconds).atZone(ZoneId.systemDefault()))

fun compactCount(n: Int): String = when {
    n >= 1_000_000 -> String.format("%.1fM", n / 1_000_000.0)
    n >= 10_000 -> "${n / 1_000}k"
    n >= 1_000 -> String.format("%.1fk", n / 1_000.0)
    else -> "$n"
}

fun relationLabel(type: String): String = type.lowercase().replace('_', ' ').replaceFirstChar { it.uppercase() }

fun roleLabel(role: String): String = role.lowercase().replaceFirstChar { it.uppercase() }

fun rankingLabel(r: Ranking): String {
    val what = if (r.type == "RATED") "Highest rated" else "Most popular"
    val `when` = when {
        r.allTime -> "all time"
        r.season != null && r.year != null -> "${r.season.lowercase().replaceFirstChar { it.uppercase() }} ${r.year}"
        r.year != null -> "${r.year}"
        else -> ""
    }
    return "#${r.rank} $what $`when`".trim()
}

// --- The ensō -----------------------------------------------------------------------------------------------------

/**
 * A brush-stroke ring: a filled outline whose width swells from a thin entry to a full body and tapers to a dry tail,
 * with a slight wobble in the radius. The icon's SVGs use the same geometry (`make_icons.py`).
 *
 * [sweep] is in degrees, clockwise from [startDegrees] (0° points right, 90° down).
 */
fun ensoPath(
    center: Offset,
    radius: Float,
    width: Float,
    startDegrees: Float = 120f,
    sweep: Float = 320f,
    steps: Int = 120,
): Path {
    val outer = ArrayList<Offset>(steps + 1)
    val inner = ArrayList<Offset>(steps + 1)
    for (i in 0..steps) {
        val t = i / steps.toFloat()
        val angle = (startDegrees + sweep * t) * PI.toFloat() / 180f
        // Entry swells over the first 12%, body holds, the tail thins over the last 30%.
        val entry = (t / 0.12f).coerceAtMost(1f).pow(0.6f)
        val tail = if (t > 0.7f) (1f - (t - 0.7f) / 0.3f).pow(1.4f) else 1f
        val w = width * (0.35f + 0.65f * entry) * (0.15f + 0.85f * tail) * (1f + 0.08f * sin(t * 9f))
        val r = radius * (1f + 0.025f * sin(t * 2f * PI.toFloat() * 1.3f + 0.6f))
        val c = cos(angle)
        val s = sin(angle)
        outer += Offset(center.x + (r + w / 2) * c, center.y + (r + w / 2) * s)
        inner += Offset(center.x + (r - w / 2) * c, center.y + (r - w / 2) * s)
    }
    return Path().apply {
        moveTo(outer.first().x, outer.first().y)
        outer.drop(1).forEach { lineTo(it.x, it.y) }
        inner.asReversed().forEach { lineTo(it.x, it.y) }
        close()
    }
}

/**
 * The ensō as a progress ring: a faint full ring as the track, and the brush stroke over [fraction] of it. With no
 * known fraction, the stroke draws the open ensō (a 320° gesture) at a lower opacity.
 */
@Composable
fun EnsoRing(fraction: Float?, color: Color, track: Color, modifier: Modifier = Modifier, strokeRatio: Float = 0.16f) {
    Canvas(modifier) {
        val d = size.minDimension
        val center = Offset(size.width / 2, size.height / 2)
        val width = d * strokeRatio
        val radius = d / 2 - width / 2 - d * 0.02f
        drawCircle(track, radius = radius, center = center, style = androidx.compose.ui.graphics.drawscope.Stroke(width * 0.3f))
        if (fraction == null) {
            drawPath(ensoPath(center, radius, width, startDegrees = 120f, sweep = 320f), color.copy(alpha = 0.55f))
        } else if (fraction > 0f) {
            drawPath(ensoPath(center, radius, width, startDegrees = -90f, sweep = 360f * fraction.coerceIn(0.03f, 1f)), color)
        }
    }
}
