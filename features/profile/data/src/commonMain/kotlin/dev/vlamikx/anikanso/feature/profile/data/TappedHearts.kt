// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.profile.data

import dev.vlamikx.anikanso.core.model.FavouriteKind
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/**
 * The hearts that were tapped and that AniList hasn't answered yet. The stored Favourites have them as the Viewer wants
 * them, and whatever else is stored meanwhile must keep them so: a list that AniList gave before it had the tap doesn't.
 *
 * Look at them in the transaction that stores what comes of it.
 */
@SingleIn(AppScope::class)
@Inject
internal class TappedHearts {

    private val hearts = MutableStateFlow(emptyMap<FavouriteId, TappedHeart>())

    operator fun get(target: FavouriteId): TappedHeart? = hearts.value[target]

    /** Turns [target] over, which is stored at [place], or not at all when that is null. */
    fun tap(target: FavouriteId, place: Int?) = change(target) { heart ->
        TappedHeart(
            isWanted = place == null,
            placeOnAniList = if (heart == null) place else heart.placeOnAniList,
            taps = (heart?.taps ?: 0) + 1,
        )
    }

    /** AniList has [target] at [place], or not at all when that is null. */
    fun learn(target: FavouriteId, place: Int?) = change(target) { it?.copy(placeOnAniList = place) }

    /** The Viewer gets what AniList has. */
    fun giveUp(target: FavouriteId) = change(target) { it?.copy(isWanted = it.isOnAniList) }

    /** One tap was dealt with. After the last one the stored Favourites speak for themselves. */
    fun release(target: FavouriteId) =
        change(target) { heart -> heart?.copy(taps = heart.taps - 1)?.takeIf { it.taps > 0 } }

    /** Forgets all of them, once nothing waits for an answer any more. */
    fun clear() {
        hearts.value = emptyMap()
    }

    /** These [ids] of the [kind] as the Viewer wants them. */
    fun applyTo(kind: FavouriteKind, ids: List<Int>): List<Int> =
        hearts.value.entries.filter { (target, _) -> target.kind == kind }
            .fold(ids) { wanted, (target, heart) -> heart.applyTo(wanted, target.id) }

    private fun change(target: FavouriteId, change: (TappedHeart?) -> TappedHeart?) = hearts.update { all ->
        val heart = change(all[target])
        if (heart == null) all - target else all + (target to heart)
    }
}

/** Something that can be a Favourite. AniList's ids overlap between the kinds. */
internal data class FavouriteId(val kind: FavouriteKind, val id: Int)

/**
 * Whether the Viewer wants it to be a Favourite, where it is among those that AniList has as far as anyone knows, and how
 * many taps wait to be dealt with.
 */
internal data class TappedHeart(val isWanted: Boolean, val placeOnAniList: Int?, val taps: Int) {

    val isOnAniList: Boolean get() = placeOnAniList != null

    /** A new one goes last, and one that comes back goes where it was. */
    fun applyTo(ids: List<Int>, id: Int): List<Int> = when {
        !isWanted -> ids - id
        id in ids -> ids
        else -> ids.toMutableList().apply { add((placeOnAniList ?: size).coerceAtMost(size), id) }
    }
}
