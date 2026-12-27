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
