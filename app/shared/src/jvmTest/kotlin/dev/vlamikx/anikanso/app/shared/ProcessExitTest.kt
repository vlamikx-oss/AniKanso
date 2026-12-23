// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.app.shared

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import java.io.File
import java.lang.foreign.Linker
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Ends a process of its own, because the end of a process can't be tested inside the one that runs the tests. */
class ProcessExitTest {
    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun `the process ends with its code, though a native library's cleanup never returns`() {
        assertEquals(0, endOfAnotherProcess(code = 0))
        assertEquals(1, endOfAnotherProcess(code = 1))
    }

    @Test
    fun `what Java does at the end of a process is still done`() {
        val temporary = folder.newFile()

        endOfAnotherProcess(code = 0, temporary)

        assertFalse(temporary.exists(), "A file to delete at the exit is still there.")
    }

    /** The exit code of a process that calls [endProcess] with [code], after asking Java to delete [temporary] then. */
    private fun endOfAnotherProcess(code: Int, temporary: File = folder.newFile()): Int {
        // In a file, because the class path is longer than Windows lets a command be.
        val arguments = folder.newFile().apply {
            writeText("-cp \"${System.getProperty("java.class.path").replace("\\", "\\\\")}\"")
        }
        val output = folder.newFile()
        val process = ProcessBuilder(
            File(System.getProperty("java.home"), "bin/java").path,
            "--enable-native-access=ALL-UNNAMED",
            "@$arguments",
            EndingProcess::class.java.name,
            code.toString(),
            temporary.path,
        ).redirectErrorStream(true).redirectOutput(output).start()
        try {
            assertTrue(process.waitFor(20, TimeUnit.SECONDS), "The process didn't end. ${output.readText()}")
        } finally {
            process.destroyForcibly().waitFor()
        }
        assertEquals("", output.readText())
        return process.exitValue()
    }
}

/** The process that [ProcessExitTest] starts. */
internal object EndingProcess {
    @JvmStatic
    fun main(args: Array<String>) {
        val (code, temporary) = args
        File(temporary).deleteOnExit()
        // Stands in for libGLX, whose cleanup can wait for a lock forever: `pause` returns only for a signal. Windows
        // and macOS have no `on_exit`, and no such cleanup.
        if (System.getProperty("os.name") == "Linux") {
            callAtExit(Linker.nativeLinker().defaultLookup().findOrThrow("pause"))
        }
        endProcess(code.toInt())
    }
}
