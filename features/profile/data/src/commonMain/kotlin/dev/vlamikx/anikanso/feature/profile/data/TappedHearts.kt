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
 * them. This knows what AniList has besides, so that a heart that fails goes back to that, whatever was fetched or tapped
 * meanwhile.
 *
 * Change it in the transaction that stores what comes of it.
 */
@SingleIn(AppScope::class)
@Inject
internal class TappedHearts {

    /** Only of the kinds with a heart that waits. */
    private val kinds = MutableStateFlow(emptyMap<FavouriteKind, TappedKind>())

    operator fun get(target: FavouriteId): TappedHeart? = kinds.value[target.kind]?.hearts?.get(target.id)

    /** Whether AniList has [target], as far as anyone knows. */
    fun isOnAniList(target: FavouriteId): Boolean = target.id in kinds.value[target.kind]?.onAniList.orEmpty()

    /** Whether there is nothing to ask of AniList for [target]. */
    fun isSettled(target: FavouriteId): Boolean = this[target]?.let { it.isWanted == isOnAniList(target) } ?: true

    /** These [ids] of the [kind] as the Viewer wants them. */
    fun asWanted(kind: FavouriteKind, ids: List<Int>): List<Int> =
        kinds.value[kind]?.copy(onAniList = ids)?.wanted ?: ids

    /** Turns [target] over, of whose kind these are [stored], and gives what is to be stored now. */
    fun tap(target: FavouriteId, stored: List<Int>): List<Int> {
        kinds.update { all ->
            val kind = all[target.kind] ?: TappedKind(onAniList = stored)
            val taps = kind.hearts[target.id]?.taps ?: 0
            all + (target.kind to kind.with(target.id, TappedHeart(isWanted = target.id !in stored, taps = taps + 1)))
        }
        return asWanted(target.kind, kinds.value[target.kind]?.onAniList ?: stored)
    }

    /** AniList has [ids] of the [kind]. */
    fun learn(kind: FavouriteKind, ids: List<Int>) = change(kind) { it.copy(onAniList = ids) }

    /** AniList has [target] now, as the last one, or no longer. */
    fun learn(target: FavouriteId, isThere: Boolean) = change(target.kind) {
        when {
            !isThere -> it.copy(onAniList = it.onAniList - target.id)
            target.id in it.onAniList -> it
            else -> it.copy(onAniList = it.onAniList + target.id)
        }
    }

    /** The Viewer put the [kind] in this [order], and AniList is to have it so as well. */
    fun arrange(kind: FavouriteKind, order: List<Int>) =
        change(kind) { it.copy(onAniList = it.onAniList.arrangedAs(order)) }

    /**
     * The Viewer gets what AniList has of [target], for this [failure], which every tap that waits then ends with. Gives
     * what is to be stored of its kind, or null when nobody waits for it any more.
     */
    fun giveUp(target: FavouriteId, failure: Throwable): List<Int>? {
        change(target.kind) { kind ->
            val heart = kind.hearts[target.id] ?: return@change kind
            kind.with(target.id, heart.copy(isWanted = target.id in kind.onAniList, failure = failure))
        }
        return kinds.value[target.kind]?.wanted
    }

    /** One tap was dealt with. After the last one the stored Favourites speak for themselves. */
    fun release(target: FavouriteId) = change(target.kind) { kind ->
        val heart = kind.hearts[target.id] ?: return@change kind
        if (heart.taps > 1) {
            kind.with(target.id, heart.copy(taps = heart.taps - 1))
        } else {
            kind.copy(hearts = kind.hearts - target.id)
        }
    }

    /** Forgets all of them, once nothing waits for an answer any more. */
    fun clear() {
        kinds.value = emptyMap()
    }

    private fun change(kind: FavouriteKind, change: (TappedKind) -> TappedKind) = kinds.update { all ->
        val changed = all[kind]?.let(change)
        if (changed == null || changed.hearts.isEmpty()) all - kind else all + (kind to changed)
    }
}

/** Something that can be a Favourite. AniList's ids overlap between the kinds. */
internal data class FavouriteId(val kind: FavouriteKind, val id: Int)

/**
 * Whether the Viewer wants it to be a Favourite, how many taps wait to be dealt with, and why AniList didn't take the
 * last of them, if so.
 */
internal data class TappedHeart(val isWanted: Boolean, val taps: Int, val failure: Throwable? = null)

/** What AniList has of a kind, in its order, and the [hearts] over it by their id, the one tapped first first. */
private data class TappedKind(val onAniList: List<Int>, val hearts: Map<Int, TappedHeart> = emptyMap()) {

    /** A new one goes last, and one that is still on AniList is where it was. */
    val wanted: List<Int>
        get() = onAniList.filter { hearts[it]?.isWanted != false } +
            hearts.filter { (id, heart) -> heart.isWanted && id !in onAniList }.keys

    fun with(id: Int, heart: TappedHeart) = copy(hearts = hearts + (id to heart))
}
