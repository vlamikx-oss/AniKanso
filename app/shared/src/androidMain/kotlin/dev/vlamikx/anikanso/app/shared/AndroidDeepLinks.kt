// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.app.shared

import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.navigation3.runtime.NavKey
import dev.vlamikx.anikanso.core.navigation.DeepLinkCodec
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow

/**
 * The deep links an activity receives, such as `anikanso://app/character/42` (ADR-0033). [scheme] and [host] are the
 * ones the manifest's intent filter declares. Create one per activity, and pass it to [App].
 */
class AndroidDeepLinks(graph: AppGraphBase, private val scheme: String, private val host: String) {

    private val codec = DeepLinkCodec(graph.navKeySerializers)
    private val arrived = Channel<NavKey>(Channel.CONFLATED)

    internal var openedLink: NavKey? = null
        private set

    internal val newLinks: Flow<NavKey> = arrived.receiveAsFlow()

    /** Call from `onCreate` when there's no saved state: a restored back stack already holds the link. */
    fun opened(intent: Intent) {
        openedLink = read(intent)
    }

    /** Call from `onNewIntent`, which a `singleTop` activity gets for a link that arrives while it runs. */
    fun arrived(intent: Intent) {
        read(intent)?.let(arrived::trySend)
    }

    /**
     * The screen [intent] links to, or null when it isn't a link of ours. The activity is exported, so any app can send
     * it any intent: only a path the codec knows gets through.
     */
    private fun read(intent: Intent): NavKey? {
        // Reopening the app from recents hands back the intent it was first started with, which mustn't open again.
        if (intent.action != Intent.ACTION_VIEW || intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) {
            return null
        }
        val uri = intent.data ?: return null
        if (uri.scheme != scheme || uri.host != host) return null
        return uri.encodedPath?.let(codec::decode)
    }
}

/**
 * The whole app on Android, opened on the screens [deepLinks] link to. Its test tags are resource IDs too, which is how
 * the smoke test's Maestro flow finds a screen in any language (ADR-0060).
 */
@Composable
fun App(graph: AppGraphBase, deepLinks: AndroidDeepLinks, modifier: Modifier = Modifier) {
    App(
        graph = graph,
        modifier = modifier.semantics { testTagsAsResourceId = true },
        openedLink = deepLinks.openedLink,
        newLinks = deepLinks.newLinks,
    )
}
