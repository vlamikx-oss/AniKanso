// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso

import android.content.Intent
import android.os.Bundle
import android.view.KeyboardShortcutGroup
import android.view.Menu
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.lifecycleScope
import dev.vlamikx.anikanso.app.shared.AndroidDeepLinks
import dev.vlamikx.anikanso.app.shared.App
import dev.vlamikx.anikanso.app.shared.NamedShortcut
import dev.vlamikx.anikanso.app.shared.askForNotifications
import dev.vlamikx.anikanso.app.shared.keyboardShortcutGroup
import dev.vlamikx.anikanso.app.shared.namedKeyboardShortcuts
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private lateinit var deepLinks: AndroidDeepLinks

    /** The app's keyboard shortcuts with their names, read once the activity starts. Empty until then. */
    private var shortcuts: List<NamedShortcut> = emptyList()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        val graph = (application as AniKansoApplication).graph
        deepLinks =
            AndroidDeepLinks(this, graph, scheme = BuildConfig.DEEP_LINK_SCHEME, host = BuildConfig.DEEP_LINK_HOST)
        askForNotifications(this, graph)
        // The names are string resources, and reading one suspends, so they are read ahead of the helper asking.
        lifecycleScope.launch { shortcuts = namedKeyboardShortcuts() }
        setContent {
            App(graph, deepLinks)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        deepLinks.arrived(intent)
    }

    /** Lists the app's shortcuts in the Keyboard Shortcut Helper, which Meta+/ opens. */
    override fun onProvideKeyboardShortcuts(data: MutableList<KeyboardShortcutGroup>, menu: Menu?, deviceId: Int) {
        super.onProvideKeyboardShortcuts(data, menu, deviceId)
        if (shortcuts.isNotEmpty()) data += keyboardShortcutGroup(getString(R.string.app_name), shortcuts)
    }
}
