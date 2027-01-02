// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.app.shared

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.window.FrameWindowScope
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import co.touchlab.kermit.Logger
import dev.vlamikx.anikanso.core.common.BuildInfo
import dev.vlamikx.anikanso.core.ui.KeyboardShortcutState
import dev.vlamikx.anikanso.core.ui.LocalOnDrawn
import dev.zacsweers.metro.createGraphFactory
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import java.awt.GraphicsEnvironment
import java.awt.Rectangle

private const val WINDOW_TITLE = "AniKanso"

private val log = Logger.withTag("DesktopShell")

/**
 * Runs [app] on the desktop. If it runs already, has that one show its window and exits (ADR-0071). Otherwise sets up
 * logging, creates the dependency graph, starts the automatic Syncs and the background work, and opens the window, with the app's menu bar, where the user left it the last time (ADR-0050). Once the window
 * is closed, keeps where it was, sends the Viewer's edits and exits the process. A smoke test does neither.
 *
 * [icon] is the window's, the same as the launcher's. With a [smokeTest], the app prints [nameTakenLine], and
 * [homeDrawnLine] once Home is drawn, does what the test asks for and exits:
 * `scripts/ci/desktop-smoke.sh` starts the packaged app that way, and packaging does to train the AOT cache (ADR-0049,
 * ADR-0077).
 */
fun runDesktopApp(app: DesktopApp, buildInfo: BuildInfo, icon: Painter?, smokeTest: SmokeTest?): Nothing {
    configureLogging(buildInfo)
    // Before the graph, which opens the database.
    val instance = when (
        val launch = runBlocking {
            launchAs(app.busName, buildInfo.offlineSample, ::openSessionBus)
        }
    ) {
        is Launch.Runs -> launch.instance
        Launch.Ends -> endProcess(0)
    }
    if (smokeTest != null && instance != null) println(nameTakenLine(app.busName))
    val graph = createGraphFactory<AppGraph.Factory>().create(app.appDirs(), buildInfo, instance)
    graph.syncTriggers.startOnDesktop()
    graph.backgroundWork.start()
    // Read before the window opens, so it opens in its place rather than moving there.
    val windowState = runBlocking { graph.settingsStore.restoredWindowState(screenBounds()) }
    var floatingBounds: State<FloatingBounds>? = null
    var exitCode = 0
    application(exitProcessOnExit = false) {
        val shortcuts = remember { KeyboardShortcutState() }
        val close = {
            instance?.closing()
            exitApplication()
        }
        Window(onCloseRequest = close, state = windowState, title = WINDOW_TITLE, icon = icon) {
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
                            close()
                        }
                    }
                }
            }
            CompositionLocalProvider(LocalOnDrawn provides onDrawn) {
                App(graph, newLinks = instance?.links ?: emptyFlow(), shortcuts = shortcuts)
            }
            if (instance != null) ComeToTheFront(instance)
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

/**
 * Brings the window to the front whenever [instance] is asked to, and restores it if it is minimised. Where the desktop
 * lets no app take the focus, it marks the window in its task bar instead.
 */
@Composable
private fun FrameWindowScope.ComeToTheFront(instance: RunningInstance) = LaunchedEffect(instance) {
    instance.raises.collect {
        window.isMinimized = false
        window.toFront()
        window.requestFocus()
    }
}

/** The bounds of every screen, in the units of a window's position. */
private fun screenBounds(): List<Rectangle> =
    GraphicsEnvironment.getLocalGraphicsEnvironment().screenDevices.map { it.defaultConfiguration.bounds }
