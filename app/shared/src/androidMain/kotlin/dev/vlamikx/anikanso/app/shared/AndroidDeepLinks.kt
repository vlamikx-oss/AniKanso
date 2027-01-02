// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.app.shared

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.view.ViewTreeObserver
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.navigation3.runtime.NavKey
import dev.vlamikx.anikanso.core.navigation.DeepLinkCodec
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.transform

/**
 * The deep links [activity] receives: ours, such as `anikanso://app/character/42` (ADR-0033), and AniList's own, such as
 * `https://anilist.co/character/42/A-Name` (ADR-0067). [scheme] and [host] are those of ours, which the manifest's intent
 * filter declares. Create one in each `onCreate`, after `super.onCreate`, and pass it to [App].
 *
 * The system may recreate the activity before the app has read its settings and drawn anything. There is no back stack
 * to save by then, so saved state doesn't mean that the link was opened.
 */
class AndroidDeepLinks(
    activity: ComponentActivity,
    graph: AppGraphBase,
    private val scheme: String,
    private val host: String,
) {

    private val codec = DeepLinkCodec(graph.navKeySerializers)
    private val arrived = Channel<NavKey>(Channel.CONFLATED)

    /** The link that arrived last, until the app has opened it. It is saved with the activity. */
    private var waiting: NavKey? = null

    /** The link that started the activity, also when it is recreated: a back stack that is restored ignores it. */
    internal val openedLink: NavKey? = read(activity.intent)

    /** The links to open on the back stack there is. */
    internal val newLinks: Flow<NavKey> = arrived.receiveAsFlow().transform { link ->
        emit(link)
        waiting = null
    }

    init {
        val saved = activity.savedStateRegistry
        saved.consumeRestoredStateForKey(WAITING_LINK)?.getString(WAITING_LINK)?.let(codec::decode)?.let(::open)
        saved.registerSavedStateProvider(WAITING_LINK) {
            Bundle().apply { waiting?.let { putString(WAITING_LINK, codec.encode(it)) } }
        }
    }

    /** Call from `onNewIntent`, which a `singleTop` activity gets for a link that arrives while it exists. */
    fun arrived(intent: Intent) {
        read(intent)?.let(::open)
    }

    private fun open(link: NavKey) {
        waiting = link
        arrived.trySend(link)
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
        if (uri.scheme != scheme || uri.host != host) return codec.decodeAniListLink(uri.toString())
        return uri.encodedPath?.let(codec::decode)
    }
}

/** Where the activity's saved state has the path of the link that waits to be opened. */
private const val WAITING_LINK = "dev.vlamikx.anikanso.waitingLink"

/**
 * The whole app on Android, opened on the screens [deepLinks] link to. Its test tags are resource IDs too, which is how
 * the smoke test's Maestro flow finds a screen in any language (ADR-0060). The splash stays until there is something to
 * draw, as the empty window under it has the system's colour, not the app's.
 */
@Composable
fun App(graph: AppGraphBase, deepLinks: AndroidDeepLinks, modifier: Modifier = Modifier) {
    val view = LocalView.current
    val firstDraw = remember(view) { HeldFirstDraw(view) }
    CompositionLocalProvider(LocalUriHandler provides rememberOutsideUriHandler()) {
        App(
            graph = graph,
            modifier = modifier.semantics { testTagsAsResourceId = true },
            sheetFrame = remember { AppSheet(Modifier.semantics { testTagsAsResourceId = true }) },
            openedLink = deepLinks.openedLink,
            newLinks = deepLinks.newLinks,
            onStart = { firstDraw.release() },
        )
    }
}

/** Keeps the window of [view] from drawing, and so the splash on the screen, until [release]. */
private class HeldFirstDraw(private val view: View) {

    private var held = true

    init {
        view.viewTreeObserver.addOnPreDrawListener(
            object : ViewTreeObserver.OnPreDrawListener {
                override fun onPreDraw(): Boolean {
                    if (!held) view.viewTreeObserver.removeOnPreDrawListener(this)
                    return !held
                }
            },
        )
    }

    fun release() {
        if (!held) return
        held = false
        view.invalidate()
    }
}
