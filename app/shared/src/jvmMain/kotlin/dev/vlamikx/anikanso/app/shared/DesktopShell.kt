// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.app.shared

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import co.touchlab.kermit.Logger
import dev.vlamikx.anikanso.core.common.AppDirs
import dev.vlamikx.anikanso.core.common.BuildInfo
import dev.vlamikx.anikanso.core.ui.KeyboardShortcutState
import dev.vlamikx.anikanso.core.ui.LocalOnDrawn
import dev.zacsweers.metro.createGraphFactory
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import java.awt.GraphicsEnvironment
import java.awt.Rectangle

private const val WINDOW_TITLE = "AniKanso"

private val log = Logger.withTag("DesktopShell")

/**
 * Runs the desktop app: sets up logging, creates the dependency graph, starts the automatic Syncs and the background
 * work, and opens the window, with the app's menu bar, where the user left it the last time (ADR-0050). Once the window
 * is closed, keeps where it was, sends the Viewer's edits and exits the process. A smoke test does neither.
 *
 * [appDirs] says where the app keeps its files, and [icon] is the window's, the same as the launcher's. With a
 * [smokeTest], the app prints [homeDrawnLine] once Home is drawn, does what the test asks for and exits:
 * `scripts/ci/desktop-smoke.sh` starts the packaged app that way, and packaging does to train the AOT cache (ADR-0049,
 * ADR-0077).
 */
fun runDesktopApp(appDirs: AppDirs, buildInfo: BuildInfo, icon: Painter?, smokeTest: SmokeTest?): Nothing {
    configureLogging(buildInfo)
    val graph = createGraphFactory<AppGraph.Factory>().create(appDirs, buildInfo)
    graph.syncTriggers.startOnDesktop()
    graph.backgroundWork.start()
    // Read before the window opens, so it opens in its place rather than moving there.
    val windowState = runBlocking { graph.settingsStore.restoredWindowState(screenBounds()) }
    var floatingBounds: State<FloatingBounds>? = null
    var exitCode = 0
    application(exitProcessOnExit = false) {
        val shortcuts = remember { KeyboardShortcutState() }
        Window(onCloseRequest = ::exitApplication, state = windowState, title = WINDOW_TITLE, icon = icon) {
            floatingBounds = rememberFloatingBounds(windowState)
            AppMenuBar(shortcuts)
            val isFocused = LocalWindowInfo.current.isWindowFocused
            SideEffect { if (isFocused) graph.keyringPrompts.onWindowFocused() }
            val scope = rememberCoroutineScope()
            val onDrawn: () -> Unit = remember {
                {
                    if (smokeTest != null) {
                        println(homeDrawnLine(processAge(graph.clock)))
                        scope.launch {
                            if (smokeTest == SmokeTest.Live && !loadsFromAniList(graph.discoverRepository)) exitCode = 1
                            exitApplication()
                        }
                    }
                }
            }
            CompositionLocalProvider(LocalOnDrawn provides onDrawn) { App(graph, shortcuts = shortcuts) }
            OpenAtTheRequestedSize(windowState)
        }
    }
    // The window is gone. Written before the process exits, so the write can't be cut short.
    if (smokeTest == null) {
        runBlocking { graph.settingsStore.saveWindowPlacement(windowState, floatingBounds?.value) }
            .onFailure { log.w(it) { "The window's placement couldn't be kept for the next launch." } }
        runBlocking { graph.libraryOutbox.sendBeforeExit() }
    }
    // Swing's threads keep the process running, so something has to end it. Letting `application` do it can hang.
    endProcess(exitCode)
}

/** The bounds of every screen, in the units of a window's position. */
private fun screenBounds(): List<Rectangle> =
    GraphicsEnvironment.getLocalGraphicsEnvironment().screenDevices.map { it.defaultConfiguration.bounds }
