// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.app.shared

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import co.touchlab.kermit.Logger
import dev.vlamikx.anikanso.core.common.AppDirs
import dev.vlamikx.anikanso.core.common.BuildInfo
import dev.vlamikx.anikanso.core.ui.KeyboardShortcutState
import dev.vlamikx.anikanso.core.ui.LocalOnDrawn
import dev.zacsweers.metro.createGraphFactory
import kotlinx.coroutines.runBlocking
import java.awt.GraphicsEnvironment
import java.awt.Rectangle
import kotlin.system.exitProcess
import kotlin.time.Duration
import kotlin.time.Instant
import kotlin.time.toKotlinInstant

private const val WINDOW_TITLE = "AniKanso"

private val log = Logger.withTag("DesktopShell")

/**
 * Runs the desktop app: sets up logging, creates the dependency graph, starts the automatic Syncs and opens the
 * window, with the app's menu bar, where the user left it the last time (ADR-0050). Keeps where the window is once it is
 * closed, and exits the process. A smoke test keeps nothing.
 *
 * [appDirs] says where the app keeps its files, and [icon] is the window's, the same as the launcher's. With
 * [smokeTest], the app prints [smokeTestPassed] and exits once Home is drawn: `scripts/ci/desktop-smoke.sh` starts the
 * packaged app that way (ADR-0049, ADR-0077).
 */
fun runDesktopApp(appDirs: AppDirs, buildInfo: BuildInfo, icon: Painter?, smokeTest: Boolean): Nothing {
    configureLogging(buildInfo)
    val graph = createGraphFactory<AppGraph.Factory>().create(appDirs, buildInfo)
    graph.syncTriggers.startOnDesktop()
    // Read before the window opens, so it opens in its place rather than moving there.
    val windowState = runBlocking { graph.settingsStore.restoredWindowState(screenBounds()) }
    var floatingBounds: State<FloatingBounds>? = null
    application(exitProcessOnExit = false) {
        val shortcuts = remember { KeyboardShortcutState() }
        Window(onCloseRequest = ::exitApplication, state = windowState, title = WINDOW_TITLE, icon = icon) {
            floatingBounds = rememberFloatingBounds(windowState)
            AppMenuBar(shortcuts)
            val onDrawn = remember {
                {
                    if (smokeTest) {
                        println(smokeTestPassed(homeDrawnIn = graph.clock.now() - processStart()))
                        exitApplication()
                    }
                }
            }
            CompositionLocalProvider(LocalOnDrawn provides onDrawn) { App(graph, shortcuts = shortcuts) }
            OpenAtTheRequestedSize(windowState)
        }
    }
    // The window is gone. Written before the process exits, so the write can't be cut short.
    if (!smokeTest) {
        runBlocking { graph.settingsStore.saveWindowPlacement(windowState, floatingBounds?.value) }
            .onFailure { log.w(it) { "The window's placement couldn't be kept for the next launch." } }
    }
    // What `application` does by itself otherwise: Swing's threads would keep the process running.
    exitProcess(0)
}

/** The line a smoke test prints once Home is drawn. `scripts/ci/desktop-smoke.sh` looks for it: change both. */
internal fun smokeTestPassed(homeDrawnIn: Duration): String =
    "anikanso: smoke test: Home drawn in ${homeDrawnIn.inWholeMilliseconds} ms"

/** When the system started this process, before the Java runtime was up. Linux and Windows always say it. */
private fun processStart(): Instant = ProcessHandle.current().info().startInstant().orElseThrow().toKotlinInstant()

/** The bounds of every screen, in the units of a window's position. */
private fun screenBounds(): List<Rectangle> =
    GraphicsEnvironment.getLocalGraphicsEnvironment().screenDevices.map { it.defaultConfiguration.bounds }
