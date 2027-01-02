// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.app.shared

import androidx.navigation3.runtime.NavKey
import co.touchlab.kermit.Logger
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow
import org.freedesktop.dbus.exceptions.DBusException
import org.freedesktop.dbus.exceptions.DBusExecutionException
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/**
 * This process as the one instance of the app on the session [bus], where it has [name] (ADR-0071). Another launch and a
 * click on a notification ask it for the window, which follows [raises] and [links]. What is asked for before there is a
 * window waits for it.
 */
class RunningInstance internal constructor(internal val bus: SessionBus, private val name: String) {

    private val raised = Channel<Unit>(Channel.CONFLATED)
    private val opened = Channel<NavKey>(Channel.CONFLATED)

    /** Each time the window is to come to the front. */
    internal val raises: Flow<Unit> = raised.receiveAsFlow()

    /** The screens to open, as Android's deep links are opened. */
    internal val links: Flow<NavKey> = opened.receiveAsFlow()

    internal fun raise() {
        raised.trySend(Unit)
    }

    /** Opens [screen] and shows the window. */
    internal fun open(screen: NavKey) {
        opened.trySend(screen)
        raise()
    }

    /**
     * Says that there is no window to raise any more. The name stays taken until the process ends, because until then it
     * uses the database, and so a launch meanwhile waits.
     */
    internal fun closing() = bus.stopAnswering(name)
}

/** What a launch of the app is to do. */
internal sealed interface Launch {

    /** Open the window. [instance] is null where nothing looks for another one: in the Offline sample, or with no bus. */
    class Runs(val instance: RunningInstance?) : Launch

    /** End at once: the app runs already, and shows its window. */
    data object Ends : Launch
}

/**
 * Takes [name] on the session bus that [openBus] connects to, or has the process that has it show its window. Call it
 * before the database is opened, which has room for one process. The [offlineSample] keeps its database in memory, so
 * any number of it may run.
 */
internal suspend fun launchAs(name: String, offlineSample: Boolean, openBus: () -> SessionBus?): Launch {
    val bus = (if (offlineSample) null else openBus()) ?: return Launch.Runs(null)
    return try {
        bus.takeNameOrRaise(name)
    } catch (e: DBusException) {
        alone(e)
    } catch (e: DBusExecutionException) {
        alone(e)
    }
}

private suspend fun SessionBus.takeNameOrRaise(name: String): Launch {
    val instance = RunningInstance(this, name)
    // First, so that whoever finds the name taken also finds someone who answers.
    answerActivate(name, instance::raise)
    repeat((ClosingWait / ClosingPoll).toInt()) {
        if (takeName(name)) return Launch.Runs(instance)
        val answers = try {
            if (activate(name)) return Launch.Ends
            true
        } catch (e: DBusExecutionException) {
            log.i(e) { "The app that has $name didn't answer." }
            false
        }
        // Its window is closed, and it sends the last edits. Or it ended just now, before it could answer.
        delay(ClosingPoll)
        // One that is still there without an answer hangs, with the database open.
        if (!answers) return if (takeName(name)) Launch.Runs(instance) else Launch.Ends
    }
    log.w { "The app that has $name doesn't end, so this one can't start." }
    return Launch.Ends
}

/** With a bus that fails, the app runs as with none. */
private fun alone(cause: Exception): Launch {
    log.w(cause) { "The session bus doesn't answer." }
    return Launch.Runs(null)
}

/** More than a process may take for its last edits once its window is closed. */
private val ClosingWait = 10.seconds
private val ClosingPoll = 200.milliseconds

private val log = Logger.withTag("RunningInstance")
