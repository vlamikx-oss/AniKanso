// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.buildlogic

import org.gradle.testkit.runner.GradleRunner
import org.gradle.testkit.runner.TaskOutcome
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import java.io.File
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

    @get:Rule
    val aniList = StandInAniList()

    @get:Rule
    val animeThemes = StandInAniList()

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

        aniList.answer(null)
        assertOutage("no answer within 1 s", "-Ptimeout=1")
        aniList.answer(503, "<html>")
        assertOutage("HTTP 503")
        aniList.answer(524, "<html>")
        assertOutage("HTTP 524")
        aniList.answer(
            403,
            """{"errors":[{"message":"The AniList API has been temporarily disabled.","status":403}]}""",
        )
        assertOutage("HTTP 403")
        aniList.answer(429, "")
        assertOutage("HTTP 429 twice")
        assertEquals(4, aniList.requests, "Each task waits out Retry-After and asks once more.")
        aniList.stop()
        assertOutage(reason = "")
    }

    @Test
    fun `an answer that is neither an outage nor a schema fails both`() {
        setUp("query Media { Media { id } }")

        aniList.answer(403, "<html>Blocked</html>")
        assertContains(
            run("ciWatch").buildAndFail().output,
            "[AF-RELEASE-08] AniList's live schema couldn't be read: HTTP 403, at ${aniList.url}. Fix: ",
        )
        aniList.answer(200, "<html>")
        assertContains(
            run("ciRelease").buildAndFail().output,
            "couldn't be read: the answer isn't an introspected schema",
        )
    }

    @Test
    fun `an outage fails ciWatch too when skipping is off`() {
        setUp("query Media { Media { id } }")
        aniList.answer(503, "")

        val output = run("ciWatch", "-Panikanso.liveChecks.skipOnOutage=false").buildAndFail().output

        assertContains(output, "[AF-RELEASE-08] AniList's live schema couldn't be downloaded: HTTP 503")
    }

    @Test
    fun `an outage leaves no schema of an earlier run to check against`() {
        setUp("query Media { Media { id } }")
        run("ciWatch").build()
        aniList.answer(503, "")

        val result = run("ciWatch").build()

        assertEquals(TaskOutcome.SKIPPED, result.task(":checkLiveSchema")?.outcome)
        assertFalse(schema.exists())
    }

    @Test
    fun `AnimeThemes' documents are checked apart from AniList's, and never by ciRelease`() {
        // The other API has neither field.
        setUp("query Media { Media { id } }")
        animeThemes.answer(200, INTROSPECTION.replace("\"Media\"", "\"Anime\""))
        file("build.gradle.kts").appendText("\ngraphqlSchema { animeThemes(\"${animeThemes.url}\") }\n")
        val document = file("src/commonMain/graphql-animethemes/Anime.graphql")

        document.writeText("query Anime { Anime { id } }")
        run("ciWatch").build()

        document.writeText("query Anime { Anime { id gone } }")
        assertContains(
            run("ciWatch").buildAndFail().output,
            "[AF-RELEASE-08] AnimeThemes.moe's live schema rejects query Anime, field Anime.gone: Can't query `gone` " +
                "on type `Anime`, at src/commonMain/graphql-animethemes/Anime.graphql:1. Fix: change the operation",
        )
        assertEquals(null, run("ciRelease").build().task(":checkLiveSchemaAnimeThemes"))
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
        aniList.answer(200, INTROSPECTION)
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
            graphqlSchema { introspectionUrl = "${aniList.url}" }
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
