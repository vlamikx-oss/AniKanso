// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.buildlogic

import groovy.json.JsonOutput
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.Project
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.provider.Provider
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.api.tasks.TaskProvider
import org.gradle.kotlin.dsl.register
import org.gradle.work.DisableCachingByDefault
import java.io.IOException
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.util.concurrent.ExecutionException
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException

/**
 * Downloads a GraphQL API's live schema by introspection. While the API isn't answering, it fails with
 * `[AF-RELEASE-08]`, or with [skipOnOutage] warns and leaves no [schema]. It runs every time.
 */
@DisableCachingByDefault(because = "It depends on what the server answers.")
abstract class DownloadLiveSchemaTask : DefaultTask() {
    /** The API's name, for the messages. */
    @get:Input
    abstract val service: Property<String>

    @get:Input
    abstract val endpoint: Property<String>

    /** Whether an API that isn't answering is a warning instead of a failure. */
    @get:Input
    abstract val skipOnOutage: Property<Boolean>

    /** Whether to print the warning so that GitHub shows it on the run's page. */
    @get:Input
    abstract val onGitHub: Property<Boolean>

    /** How long the whole answer may take. */
    @get:Input
    abstract val timeoutSeconds: Property<Int>

    /** The downloaded schema, in the schema language, like the committed one. */
    @get:OutputFile
    abstract val schema: RegularFileProperty

    init {
        outputs.upToDateWhen { false }
    }

    @TaskAction
    fun download() {
        val file = schema.get().asFile
        // An earlier run's schema isn't the live one.
        file.delete()
        when (val answer = askTwice()) {
            is LiveSchemaAnswer.Schema -> file.writeText(answer.sdl)

            is LiveSchemaAnswer.NotAnswering -> outage(answer.reason)

            is LiveSchemaAnswer.RateLimited -> outage("HTTP 429 twice")

            is LiveSchemaAnswer.Unreadable -> fail(
                "${service.get()}'s live schema couldn't be read: ${answer.reason}",
                fix = "change INTROSPECTION_QUERY in LiveSchema.kt to what the endpoint accepts",
            )
        }
    }

    private fun outage(reason: String) {
        val what = "${service.get()}'s live schema couldn't be downloaded: $reason"
        if (!skipOnOutage.get()) fail(what, fix = "wait until ${service.get()} answers, then run the release again")
        val prefix = if (onGitHub.get()) "::warning::" else ""
        logger.warn("$prefix$what, so no operation was checked against it.")
    }

    /** Waits out a rate limit once. A second one counts as not answering. */
    private fun askTwice(): LiveSchemaAnswer {
        val first = ask()
        if (first !is LiveSchemaAnswer.RateLimited) return first
        logger.lifecycle("${service.get()} limits the rate. Asking again in ${first.waitSeconds} s.")
        Thread.sleep(TimeUnit.SECONDS.toMillis(first.waitSeconds))
        return ask()
    }

    private fun fail(what: String, fix: String): Nothing =
        throw GradleException(AgentRule.RELEASE_08.message(what, where = endpoint.get(), fix = fix))

    private fun ask(): LiveSchemaAnswer {
        val request = HttpRequest.newBuilder(URI(endpoint.get()))
            .header("Content-Type", "application/json")
            .header("Accept", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(JsonOutput.toJson(mapOf("query" to INTROSPECTION_QUERY))))
            .build()
        // The request's own timeout ends at the headers, so the wait is for the body too.
        val answer = HttpClient.newHttpClient().sendAsync(request, HttpResponse.BodyHandlers.ofString())
        return try {
            val response = answer.get(timeoutSeconds.get().toLong(), TimeUnit.SECONDS)
            liveSchemaAnswer(
                response.statusCode(),
                response.body(),
                response.headers().firstValue("Retry-After").orElse(null),
            )
        } catch (_: TimeoutException) {
            answer.cancel(true)
            LiveSchemaAnswer.NotAnswering("no answer within ${timeoutSeconds.get()} s")
        } catch (e: ExecutionException) {
            val cause = e.cause as? IOException ?: throw e
            LiveSchemaAnswer.NotAnswering(cause.message ?: cause.javaClass.simpleName)
        }
    }
}

/**
 * Fails with `[AF-RELEASE-08]` for every GraphQL operation and fragment that the live schema rejects, so a field the
 * API removed is found before a user meets it (ADR-0031). It is skipped when [DownloadLiveSchemaTask] left no schema.
 */
@DisableCachingByDefault(because = "It reads a few small files and writes a one-line report.")
abstract class CheckLiveSchemaTask : DefaultTask() {
    /** The root project, which the paths in the messages are relative to. */
    @get:Internal
    abstract val rootDirectory: DirectoryProperty

    /** The API's name, for the messages. */
    @get:Input
    abstract val service: Property<String>

    /** Every module's operations and fragments for this API. */
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val documents: ConfigurableFileCollection

    /** The live schema, as a collection so that a missing file skips the task instead of failing its validation. */
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val schema: ConfigurableFileCollection

    /** Written when the check passes, so Gradle skips it until a document or the live schema changes. */
    @get:OutputFile
    abstract val report: RegularFileProperty

    init {
        onlyIf("the live schema was downloaded") { schema.singleFile.exists() }
    }

    @TaskAction
    fun check() {
        val files = readGraphQlFiles(documents, rootDirectory.get().asFile)
        val violations = liveSchemaViolations(service.get(), files, schema.singleFile.readText())
        if (violations.isNotEmpty()) throw GradleException(violations.joinToString(separator = "\n"))
        report.get().asFile.writeText("${service.get()}'s live schema accepts every document (files: ${files.size}).\n")
    }
}

/**
 * Registers the check of every module's documents for [api] against the schema that it serves at [endpoint]:
 * `checkLiveSchema` for AniList, `checkLiveSchemaAnimeThemes` for AnimeThemes. `ciWatch` runs both every week. The apps'
 * `ciRelease` runs AniList's too: a change at AnimeThemes costs one part of one screen (ADR-0079). `ciCheck` runs
 * neither, because a change or an outage on their side would fail unrelated pull requests (ADR-0031, ADR-0078).
 *
 * Only `ciWatch` lets an outage pass, unless [skipLiveChecksOnOutage] is off. A release waits until AniList answers.
 */
internal fun Project.registerCheckLiveSchema(
    api: GraphQlApi,
    endpoint: Provider<String>,
): TaskProvider<CheckLiveSchemaTask> {
    val download = tasks.register<DownloadLiveSchemaTask>("downloadLiveSchema${api.taskSuffix}") {
        group = "verification"
        description = "Downloads ${api.label}'s live schema into build/."
        service.set(api.label)
        this.endpoint.set(endpoint)
        skipOnOutage.set(runsTask(CI_WATCH) && skipLiveChecksOnOutage)
        onGitHub.set(providers.environmentVariable("GITHUB_ACTIONS").map { it == "true" }.orElse(false))
        timeoutSeconds.set(LIVE_SCHEMA_TIMEOUT_SECONDS)
        schema.set(layout.buildDirectory.file("liveSchema/schema${api.taskSuffix}.graphqls"))
    }
    return tasks.register<CheckLiveSchemaTask>("checkLiveSchema${api.taskSuffix}") {
        group = "verification"
        description = "Checks every ${api.label} operation and fragment against ${api.label}'s live schema."
        rootDirectory.set(isolated.rootProject.projectDirectory)
        service.set(api.label)
        documents.from(graphQlDocuments(api))
        schema.from(download.flatMap { it.schema })
        report.set(layout.buildDirectory.file("reports/checkLiveSchema${api.taskSuffix}.txt"))
    }
}

/** The path of `checkLiveSchema`, for the apps' `ciRelease`. */
internal const val LIVE_SCHEMA_CHECK_TASK = "$SCHEMA_MODULE:checkLiveSchema"

internal const val CI_WATCH = "ciWatch"
private const val LIVE_SCHEMA_TIMEOUT_SECONDS = 60
