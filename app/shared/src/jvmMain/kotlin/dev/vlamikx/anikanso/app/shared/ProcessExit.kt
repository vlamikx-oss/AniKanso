// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.app.shared

import java.lang.foreign.FunctionDescriptor
import java.lang.foreign.Linker
import java.lang.foreign.MemorySegment
import java.lang.foreign.ValueLayout
import kotlin.system.exitProcess

/**
 * Ends the process with [code], after Java's own shutdown work, but without the cleanup of the native libraries.
 *
 * On Linux that cleanup can wait forever (ADR-0050): Java stops its threads where they are, and the one that reads X11
 * events may hold Xlib's lock just then, which libGLX's cleanup needs. The system frees what they hold anyway.
 */
internal fun endProcess(code: Int): Nothing {
    try {
        // The handler that was added last is called first, with the exit code, and `_exit` ends the process on the spot.
        Linker.nativeLinker().defaultLookup().find("_exit").ifPresent(::callAtExit)
    } finally {
        // Whatever went wrong above, the process must not stay.
        exitProcess(code)
    }
}

/** Has the C library call [function] when the process exits, where it can: only glibc has `on_exit`. */
internal fun callAtExit(function: MemorySegment) {
    val linker = Linker.nativeLinker()
    val onExit = linker.defaultLookup().find("on_exit").orElse(null) ?: return
    val signature = FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS)
    // The result is ignored: when it has no room for another function, the process still has to exit without it.
    linker.downcallHandle(onExit, signature).invokeWithArguments(function, MemorySegment.NULL)
}
