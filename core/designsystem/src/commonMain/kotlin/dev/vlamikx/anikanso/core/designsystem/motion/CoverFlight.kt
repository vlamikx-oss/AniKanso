// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.designsystem.motion

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

/**
 * Lets the cover of a title fly between the screens in [content]: from the card someone opens into the title's page, and
 * back. Each screen has to be in a [CoverFlightScreen]. Without this the screens change the ordinary way.
 *
 * A list may show a title more than once, so only the cover that was opened flies, and never its twin in the next row.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun CoverFlightLayout(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    SharedTransitionLayout(modifier) {
        val flights = remember(this) { CoverFlights(this) }
        CompositionLocalProvider(LocalCoverFlights provides flights, content = content)
    }
}

/** A screen in a [CoverFlightLayout], whose [visibility] says whether it comes, goes or stays. */
@Composable
fun CoverFlightScreen(visibility: AnimatedVisibilityScope, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalScreenVisibility provides visibility, content = content)
}

/** What the screens of one [CoverFlightLayout] share: the cover that left last, for the page it opens. */
@OptIn(ExperimentalSharedTransitionApi::class)
@Stable
private class CoverFlights(val scope: SharedTransitionScope) {
    var departed: Pair<Int, CoverFlight>? = null
}

private val LocalCoverFlights = staticCompositionLocalOf<CoverFlights?> { null }
private val LocalScreenVisibility = staticCompositionLocalOf<AnimatedVisibilityScope?> { null }

/** One end of the way of a cover, for `CoverImage`. The other end has the same [id], and without one nothing flies. */
@Stable
class CoverFlight internal constructor(id: MutableState<String?>, internal var picture: Painter? = null) {
    internal var id: String? by id
}

/** The flight of the cover of a card, and what opens its title. */
@Stable
class CoverDeparture internal constructor(val flight: CoverFlight, private val onLeave: () -> Unit) {

    /** [open] with the cover of this card flying to the page. */
    fun opening(open: () -> Unit): () -> Unit = {
        onLeave()
        open()
    }
}

/** For a card that opens the page of the title [mediaId]. */
@OptIn(ExperimentalUuidApi::class)
@Composable
fun rememberCoverDeparture(mediaId: Int): CoverDeparture {
    val flights = LocalCoverFlights.current
    // Saved, so that the page finds the same card on the way back.
    val id = rememberSaveable(mediaId) { mutableStateOf<String?>(null) }
    return remember(flights, mediaId, id) {
        val flight = CoverFlight(id)
        CoverDeparture(flight) {
            flight.id = flight.id ?: Uuid.random().toString()
            flights?.departed = mediaId to flight
        }
    }
}

/**
 * For the page of the title [mediaId]: the flight of the cover that opened it, if one did.
 *
 * The page must show its cover a frame or more after it opened, as one that reads its title first does: a cover flies
 * from where its card was last laid out, and a card takes part only once it was opened.
 */
@Composable
fun rememberCoverArrival(mediaId: Int): CoverFlight {
    val departed = LocalCoverFlights.current?.departed?.takeIf { it.first == mediaId }?.second
    val id = rememberSaveable(mediaId) { mutableStateOf(departed?.id) }
    // The card's picture shows until the page has loaded its own, larger one.
    return remember(id) { CoverFlight(id, departed?.picture) }
}

/** What makes a picture of this [shape] fly, which is nothing without a [flight] that has left. */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
internal fun Flying(flight: CoverFlight?, shape: Shape, content: @Composable (Modifier) -> Unit) {
    val flights = LocalCoverFlights.current
    val visibility = LocalScreenVisibility.current
    val id = flight?.id
    val flying = if (id != null && flights != null && visibility != null) {
        val motion = MaterialTheme.motionScheme
        with(flights.scope) {
            // Scaled and not measured anew: each size on the way would load a picture of its own.
            Modifier.sharedBounds(
                sharedContentState = rememberSharedContentState(id),
                animatedVisibilityScope = visibility,
                enter = EnterTransition.None,
                exit = ExitTransition.None,
                boundsTransform = { _, _ -> motion.defaultSpatialSpec() },
                resizeMode = SharedTransitionScope.ResizeMode.scaleToBounds(ContentScale.Crop),
                clipInOverlayDuringTransition = OverlayClip(shape),
            )
        }
    } else {
        Modifier
    }
    content(flying)
}
