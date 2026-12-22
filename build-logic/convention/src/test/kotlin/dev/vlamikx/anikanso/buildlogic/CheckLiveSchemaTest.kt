// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.buildlogic

import com.sun.net.httpserver.HttpServer
import org.gradle.testkit.runner.GradleRunner
import org.gradle.testkit.runner.TaskOutcome
import org.junit.After
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import java.io.File
import java.net.InetAddress
import java.net.InetSocketAddress
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse

/**
 * `checkLiveSchema`, as `ciRelease` and `ciWatch` run it, in a throwaway project whose "AniList" is a local server.
 */
class CheckLiveSchemaTest {
    @get:Rule
    val project = TemporaryFolder()

    /** What the server answers next: an HTTP status and a body, or null to leave the request waiting. */
    @Volatile
    private var answer: Pair<Int, String>? = 200 to INTROSPECTION

    @Volatile
    private var requests = 0

    private val testIsOver = CountDownLatch(1)
    private val executor = Executors.newCachedThreadPool()
    private val server = HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0).also { server ->
        server.executor = executor
        server.createContext("/") { exchange ->
            requests++
            when (val now = answer) {
                null -> testIsOver.await()

                else -> {
                    val body = now.second.toByteArray()
                    exchange.responseHeaders["Retry-After"] = "0"
                    exchange.sendResponseHeaders(now.first, body.size.toLong())
                    exchange.responseBody.use { it.write(body) }
                }
            }
        }
        server.start()
    }
    private val address = "${server.address.hostString}:${server.address.port}"

    @After
    fun stopServer() {
        testIsOver.countDown()
        server.stop(0)
        executor.shutdownNow()
    }

    @Test
    fun `passes both when every document is valid, and writes the schema into build`() {
        setUp("query Media { Media { id } }")

        assertEquals(TaskOutcome.SUCCESS, run("ciWatch").build().task(":checkLiveSchema")?.outcome)
        // The same schema and documents, so it isn't checked again.
        assertEquals(TaskOutcome.UP_TO_DATE, run("ciRelease").build().task(":checkLiveSchema")?.outcome)
        assertContains(schema.readText(), "type Media {")
    }

    @Test
    fun `fails both when the live schema lacks a field`() {
        setUp("query Media { Media { id gone } }")

        for (task in listOf("ciWatch", "ciRelease")) {
            assertContains(
                run(task).buildAndFail().output,
                "[AF-RELEASE-08] AniList's live schema rejects query Media, field Media.gone: Can't query `gone` on " +
                    "type `Media`, at src/commonMain/graphql/Media.graphql:1. Fix: change the operation",
            )
        }
    }

    // One project for every kind of outage, so that Gradle configures it once for each of the two tasks.
    @Test
    fun `every kind of outage fails ciRelease and passes ciWatch with a warning`() {
        // The document is broken, so a pass shows that nothing was checked.
        setUp("query Media { Media { gone } }")

        answer = null
        assertOutage("no answer within 1 s", "-Ptimeout=1")
        answer = 503 to "<html>"
        assertOutage("HTTP 503")
        answer = 524 to "<html>"
        assertOutage("HTTP 524")
        answer = 403 to """{"errors":[{"message":"The AniList API has been temporarily disabled.","status":403}]}"""
        assertOutage("HTTP 403")
        answer = 429 to ""
        requests = 0
        assertOutage("HTTP 429 twice")
        assertEquals(4, requests, "Each task waits out Retry-After and asks once more.")
        server.stop(0)
        assertOutage(reason = "")
    }

    @Test
    fun `an answer that is neither an outage nor a schema fails both`() {
        setUp("query Media { Media { id } }")

        answer = 403 to "<html>Blocked</html>"
        assertContains(
            run("ciWatch").buildAndFail().output,
            "[AF-RELEASE-08] AniList's live schema couldn't be read: HTTP 403, at http://$address. Fix: ",
        )
        answer = 200 to "<html>"
        assertContains(
            run("ciRelease").buildAndFail().output,
            "couldn't be read: the answer isn't an introspected schema",
        )
    }

    @Test
    fun `an outage leaves no schema of an earlier run to check against`() {
        setUp("query Media { Media { id } }")
        run("ciWatch").build()
        answer = 503 to ""

        val result = run("ciWatch").build()

        assertEquals(TaskOutcome.SKIPPED, result.task(":checkLiveSchema")?.outcome)
        assertFalse(schema.exists())
    }

    private val schema get() = File(project.root, "build/liveSchema/schema.graphqls")

    private fun assertOutage(reason: String, vararg options: String) {
        val message = "AniList's live schema couldn't be downloaded: $reason"
        val watch = run("ciWatch", *options).build()
        assertContains(watch.output, message)
        assertContains(watch.output, "so no operation was checked against it")
        assertEquals(TaskOutcome.SKIPPED, watch.task(":checkLiveSchema")?.outcome)

        val release = run("ciRelease", *options).buildAndFail().output
        assertContains(release, "[AF-RELEASE-08] $message")
        assertContains(release, "Fix: wait until AniList answers, then run the release again.")
    }

    private fun setUp(document: String) {
        file("settings.gradle.kts").writeText("rootProject.name = \"sample\"\n")
        copyVersionCatalogInto(project.root)
        file("build.gradle.kts").writeText(
            """
            import dev.vlamikx.anikanso.buildlogic.DownloadLiveSchemaTask

            plugins {
                id("org.jetbrains.kotlin.multiplatform")
                id("anikanso.apollo.schema")
            }

            kotlin { jvm() }
            graphqlSchema { introspectionUrl = "http://$address" }
            tasks.named<DownloadLiveSchemaTask>("downloadLiveSchema") {
                providers.gradleProperty("timeout").orNull?.let { timeoutSeconds = it.toInt() }
            }
            // The apps' ciRelease depends on the check by its path.
            tasks.register("ciRelease") { dependsOn("checkLiveSchema") }
            """.trimIndent(),
        )
        file("src/commonMain/graphql/Media.graphql").writeText(document)
    }

    private fun file(path: String) = File(project.root, path).apply { parentFile.mkdirs() }

    private fun run(vararg arguments: String): GradleRunner = GradleRunner.create()
        .withProjectDir(project.root)
        .withPluginClasspath()
        .withArguments(*arguments, "--configuration-cache", "--stacktrace")

    private companion object {
        /** What a server answers for `type Query { Media: Media } type Media { id: Int }`. */
        val INTROSPECTION = """
            {"data": {"__schema": {
              "queryType": {"name": "Query"}, "mutationType": null, "subscriptionType": null, "directives": [],
              "types": [
                {"kind": "OBJECT", "name": "Query", "description": null, "interfaces": [], "fields": [
                  {"name": "Media", "description": null, "args": [], "deprecationReason": null,
                   "type": {"kind": "OBJECT", "name": "Media"}}]},
                {"kind": "OBJECT", "name": "Media", "description": null, "interfaces": [], "fields": [
                  {"name": "id", "description": null, "args": [], "deprecationReason": null,
                   "type": {"kind": "SCALAR", "name": "Int"}}]},
                {"kind": "SCALAR", "name": "Int", "description": null}
              ]
            }}}
        """.trimIndent()
    }
}
