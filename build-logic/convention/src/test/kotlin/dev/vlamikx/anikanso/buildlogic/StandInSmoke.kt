// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.buildlogic

import java.io.File

/** A script's exit code and everything it printed. */
internal class ScriptResult(val code: Int, val output: String)

/** Runs a script of `scripts/ci` with [variables], and without those of the machine or the CI run that starts it. */
internal fun runCiScript(command: List<String>, variables: Map<String, String>): ScriptResult {
    val scripts = File(checkNotNull(System.getProperty("anikanso.ciScripts")) { "Run through Gradle's test task." })
    val script = File(scripts, command.first()).invariantSeparatorsPath
    val process = ProcessBuilder(listOf("sh", script) + command.drop(1)).redirectErrorStream(true).apply {
        environment() -= listOf(
            "GITHUB_ACTIONS",
            "SKIP_ON_OUTAGE",
            "SMOKE_ATTEMPTS",
            "DEVICE_TIMEOUT_SECONDS",
            "DEVICE_LOSSES",
            "ANDROID_SERIAL",
        )
        environment() += variables
    }.start()
    val output = process.inputStream.bufferedReader().readText()
    return ScriptResult(process.waitFor(), output)
}

/**
 * `scripts/ci/android-smoke.sh` on an empty APK, with stand-ins in [folder] for `adb`, `apksigner`, `keytool` and
 * `maestro`, which note that they were called. The device is online and every flow fails, unless a test says otherwise.
 */
internal class StandInSmoke(private val folder: File) {
    /** How many times adb still answers that the device is offline. */
    var offlineAnswers = 0

    /** What each flow does, in order; the last one repeats. */
    var flows = listOf(Flow.FAILS)

    /** What the install prints when it fails; it succeeds when this is null. */
    var installError: String? = null

    enum class Flow {
        PASSES,
        FAILS,

        /** adb loses the device in the middle and has it back at once, as on CI's emulator. */
        LOSES_DEVICE,

        /** adb loses the device, and the app crashed too. */
        CRASHES_AND_LOSES_DEVICE,

        /** The device goes and doesn't come back. */
        KILLS_DEVICE,
    }

    val work = File(folder, "work")
    private val calls = File(folder, "calls.txt")

    fun calls(): List<String> = if (calls.exists()) calls.readLines() else emptyList()

    fun flowsRun() = calls().count { it.startsWith("maestro") }

    fun run(vararg variables: Pair<String, String>): ScriptResult {
        val tools = File(folder, "bin").apply { mkdirs() }
        for ((tool, body) in mapOf("adb" to ADB, "apksigner" to "", "keytool" to "", "maestro" to MAESTRO)) {
            File(tools, tool).apply {
                writeText("#!/bin/sh\necho \"$tool $*\" >>\"\$STAND_IN/calls.txt\"\n$body\n")
                setExecutable(true)
            }
        }
        File(folder, "offline").writeText("$offlineAnswers\n")
        File(folder, "flows").writeText(flows.joinToString("\n", postfix = "\n"))
        installError?.let { File(folder, "install-error").writeText("$it\n") }
        val apks = File(folder, "apk").apply { mkdirs() }
        File(apks, "output-metadata.json").writeText("""{ "elements": [ { "outputFile": "app.apk" } ] }""")
        File(apks, "app.apk").writeText("")
        return runCiScript(
            listOf("android-smoke.sh", apks.invariantSeparatorsPath, "mapping.txt", work.invariantSeparatorsPath),
            mapOf(
                "PATH" to tools.path + File.pathSeparator + System.getenv("PATH"),
                "STAND_IN" to folder.invariantSeparatorsPath,
                "GITHUB_ACTIONS" to "true",
            ) + variables,
        )
    }

    private companion object {
        val ADB =
            """
            case "$*" in
                get-state)
                    left=$(cat "${'$'}STAND_IN/offline")
                    if [ "${'$'}left" -gt 0 ]; then
                        echo $((left - 1)) >"${'$'}STAND_IN/offline"
                        echo "error: device offline" >&2
                        exit 1
                    fi
                    echo device
                    ;;
                *sys.boot_completed) echo 1 ;;
                install*)
                    if [ -f "${'$'}STAND_IN/install-error" ]; then
                        cat "${'$'}STAND_IN/install-error" >&2
                        exit 1
                    fi
                    ;;
                "logcat -b crash -d") cat "${'$'}STAND_IN/crash" 2>/dev/null ;;
            esac
            exit 0
            """.trimIndent()

        val MAESTRO =
            """
            flow=$(head -n 1 "${'$'}STAND_IN/flows")
            if [ "$(wc -l <"${'$'}STAND_IN/flows")" -gt 1 ]; then
                sed 1d "${'$'}STAND_IN/flows" >"${'$'}STAND_IN/rest"
                mv "${'$'}STAND_IN/rest" "${'$'}STAND_IN/flows"
            fi
            while [ "${'$'}1" != --test-output-dir ]; do shift; done
            mkdir -p "${'$'}2/smoke/logs"
            log="${'$'}2/smoke/logs/maestro.log"
            echo "Launch app RUNNING" >"${'$'}log"
            case "${'$'}flow" in
                PASSES) exit 0 ;;
                *LOSES_DEVICE)
                    echo "CommandFailed: Command failed (host:transport:emulator-5554): device offline" >>"${'$'}log"
                    ;;
                KILLS_DEVICE) echo 100000 >"${'$'}STAND_IN/offline" ;;
            esac
            case "${'$'}flow" in
                CRASHES*) echo "Process: dev.vlamikx.anikanso, PID: 4711" >"${'$'}STAND_IN/crash" ;;
            esac
            exit 1
            """.trimIndent()
    }
}
