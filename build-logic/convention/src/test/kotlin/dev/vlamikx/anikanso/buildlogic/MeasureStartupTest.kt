// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.buildlogic

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import java.io.File
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals

/** `scripts/measure-startup.sh` with a stand-in `adb`, whose app draws Home in the time of its next start. */
class MeasureStartupTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val calls get() = File(folder.root, "calls.txt").readLines()

    @Test
    fun `prints each start and the median, and passes at the budget`() {
        val result = measure("900", "1s23", "100", "499", "501", "300", "700", "400", "800", "200")

        assertEquals(0, result.code, result.output)
        assertContains(result.output, "Start 1: 900 ms\nStart 2: 1023 ms\nStart 3: 100 ms\n")
        assertContains(result.output, "Start 10: 200 ms\n")
        assertContains(result.output, "Home drawn in a median of 500 ms over 10 cold starts")
    }

    @Test
    fun `fails half a millisecond over the budget`() {
        val result = measure("500", "501", "400", "400", "400", "400", "600", "600", "600", "600")

        assertEquals(1, result.code, result.output)
        assertContains(result.output, "a median of 500.5 ms")
        assertContains(result.output, "over the budget")
    }

    @Test
    fun `reads seconds and minutes`() {
        val result = measure("1m2s3")

        assertContains(result.output, "Start 1: 62003 ms")
        assertContains(result.output, "a median of 62003 ms")
        assertEquals(1, result.code, result.output)
    }

    @Test
    fun `stops the app before each start, and reads only what was logged since`() {
        measure("400")

        val perStart = calls.filter { it.startsWith("shell am") || it.startsWith("logcat") }.chunked(3)
        assertEquals(10, perStart.size)
        for ((index, start) in perStart.withIndex()) {
            assertEquals("shell am force-stop dev.vlamikx.anikanso", start[0])
            assertEquals("shell am start -W -n dev.vlamikx.anikanso/.MainActivity", start[1])
            assertContains(start[2], "-T ${1_700_000_001 + index}.123")
        }
    }

    @Test
    fun `waits for a Home that is drawn after the first frame`() {
        val result = measure("400", variables = mapOf("LATE" to "1"))

        assertEquals(0, result.code, result.output)
        assertContains(result.output, "a median of 400 ms")
    }

    @Test
    fun `fails when the app isn't installed`() {
        val result = measure("400", variables = mapOf("NOT_INSTALLED" to "1"))

        assertEquals(1, result.code, result.output)
        assertContains(result.output, "dev.vlamikx.anikanso isn't installed")
    }

    /** Runs the script on starts that take [times], the last of which repeats. */
    private fun measure(vararg times: String, variables: Map<String, String> = emptyMap()): ScriptResult {
        File(folder.root, "times").writeText(times.joinToString("\n", postfix = "\n"))
        File(folder.root, "adb").apply {
            writeText(ADB)
            setExecutable(true)
        }
        return runCiScript(
            listOf("../measure-startup.sh"),
            mapOf(
                "PATH" to folder.root.path + File.pathSeparator + System.getenv("PATH"),
                "STAND_IN" to folder.root.invariantSeparatorsPath,
            ) + variables,
        )
    }

    private companion object {
        /** Its lines end as adb's do on Windows. Each start has a second of its own on the device's clock. */
        val ADB =
            """
            #!/bin/sh
            cd "${'$'}STAND_IN"
            echo "$*" >>calls.txt
            case "$*" in
                get-state) echo device ;;
                "shell pm path"*) [ -n "${'$'}NOT_INSTALLED" ] || printf 'package:/data/app/base.apk\r\n' ;;
                "shell am force-stop"*) echo start >>starts; rm -f drawn ;;
                "shell date"*) printf '%s.123456789\r\n' $((1700000000 + $(wc -l <starts))) ;;
                "shell am start"*) printf 'Status: ok\r\nLaunchState: COLD\r\n' ;;
                # Android logs it in the main buffer, one of those that logcat reads without -b.
                "logcat -d -s ActivityTaskManager:I -T "*)
                    if [ -n "${'$'}LATE" ] && [ "$(wc -l <starts)" -eq 1 ] && [ ! -f drawn ]; then touch drawn; exit; fi
                    time=$(sed -n "$(wc -l <starts)p" times)
                    [ -n "${'$'}time" ] || time=$(tail -n 1 times)
                    printf -- '--------- beginning of main\r\n'
                    printf '01-02 10:00:00.000  1500  1600 I ActivityTaskManager: '
                    printf 'Fully drawn dev.vlamikx.anikanso/.MainActivity: +%sms\r\n' "${'$'}time"
                    ;;
            esac
            """.trimIndent() + "\n"
    }
}
