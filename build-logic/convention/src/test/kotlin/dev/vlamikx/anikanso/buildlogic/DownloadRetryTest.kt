// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.buildlogic

import org.gradle.testkit.runner.GradleRunner
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import java.io.File
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals

/**
 * The download retry that gradle.properties sets, in a throwaway project that downloads one file. The properties are
 * Gradle's internal ones, so a Gradle update could drop them without a word.
 */
class DownloadRetryTest {
    @get:Rule
    val project = TemporaryFolder()

    @get:Rule
    val repository = StandInAniList()

    private val properties =
        File(checkNotNull(System.getProperty("anikanso.gradleProperties"))).readLines().filter { PREFIX in it }

    private val attempts = properties.single { "$PREFIX.max.tentatives=" in it }.substringAfter('=').toInt()

    @Test
    fun `a rate limited download is tried again until it succeeds`() {
        val limited = List(attempts - 1) { StandInAniList.Answer(status = 429, body = "") }
        repository.answer(*limited.toTypedArray(), StandInAniList.Answer(status = 200, body = "a file"))

        assertContains(download().build().output, "downloaded: a file")
    }

    @Test
    fun `a repository that keeps limiting fails the build after the last attempt`() {
        repository.answer(status = 429, body = "")

        assertContains(download().buildAndFail().output, "Received status code 429")
        assertEquals(attempts, repository.requests)
    }

    @Test
    fun `a missing file fails at once`() {
        repository.answer(status = 404, body = "")

        assertContains(download().buildAndFail().output, "Could not find sample:sample:1")
        assertEquals(1, repository.requests)
    }

    private fun download(): GradleRunner {
        file("settings.gradle.kts").writeText("""rootProject.name = "sample"""")
        // As the repository sets them, but for the first wait: a millisecond keeps the test short.
        file("gradle.properties").writeText(
            properties.joinToString("\n") { it.replace(Regex("(initial\\.backoff)=\\d+"), "$1=1") },
        )
        file("build.gradle.kts").writeText(
            """
            repositories {
                maven("${repository.url}") {
                    isAllowInsecureProtocol = true
                    metadataSources { artifact() }
                }
            }
            val sample = configurations.create("sample")
            dependencies { sample("sample:sample:1") }
            tasks.register("download") {
                val files = files(sample)
                doLast { println("downloaded: " + files.singleFile.readText()) }
            }
            """.trimIndent(),
        )
        return GradleRunner.create().withProjectDir(project.root).withArguments("download")
    }

    private fun file(path: String) = File(project.root, path)

    private companion object {
        const val PREFIX = "systemProp.org.gradle.internal.repository"
    }
}
