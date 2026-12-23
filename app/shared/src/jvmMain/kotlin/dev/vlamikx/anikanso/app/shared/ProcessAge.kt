// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.app.shared

import java.io.IOException
import kotlin.io.path.Path
import kotlin.io.path.readText
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.toKotlinInstant

/** How many of the clock ticks in `/proc/self/stat` make a second. Linux gives every program 100. */
private const val TICKS_PER_SECOND = 100

/** Where the start time is in `/proc/self/stat`, counted from the field after the program's name. */
private const val START_TIME_AFTER_NAME = 19

/**
 * How long ago the system started this process, before the Java runtime was up.
 *
 * On Linux it comes from `/proc`, to a hundredth of a second. Java counts a process's start from the boot time there,
 * which Linux gives in whole seconds, so its answer can be almost a second off. Elsewhere Java's answer and [clock] do.
 */
internal fun processAge(clock: Clock): Duration = try {
    processAge(stat = Path("/proc/self/stat").readText(), uptime = Path("/proc/uptime").readText())
} catch (_: IOException) {
    clock.now() - ProcessHandle.current().info().startInstant().orElseThrow().toKotlinInstant()
}

/** The age of the process that Linux describes in [stat], on a system that has been up for [uptime]. */
internal fun processAge(stat: String, uptime: String): Duration {
    // The name is in parentheses and may hold spaces and parentheses itself.
    val startTicks = stat.substringAfterLast(") ").split(" ")[START_TIME_AFTER_NAME].toLong()
    return uptime.substringBefore(" ").toDouble().seconds - (startTicks.toDouble() / TICKS_PER_SECOND).seconds
}
