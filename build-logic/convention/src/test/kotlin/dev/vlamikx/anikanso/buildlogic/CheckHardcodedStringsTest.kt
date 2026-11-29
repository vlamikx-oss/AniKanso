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

/** `checkHardcodedStrings` in a throwaway project with one Presentation layer. */
class CheckHardcodedStringsTest {
    @get:Rule
    val project = TemporaryFolder()

    @Test
    fun `fails on a hard-coded string in a composable, naming the file and line`() {
        setUp()
        file("$SCREEN_FOLDER/Greeting.kt").writeText(
            """
            @Composable
            fun Greeting() {
                Text("Hello")
            }
            """.trimIndent(),
        )

        val output = checkHardcodedStrings().buildAndFail().output

        assertContains(output, "[AF-L10N-02] \"Hello\" is shown as it is at $SCREEN_FOLDER/Greeting.kt:3.")
        assertContains(output, "Fix: add it to features/greeting/presentation/src/commonMain/composeResources/")
    }

    @Test
    fun `passes when composables read their strings from resources, and ignores tests`() {
        setUp()
        file("$SCREEN_FOLDER/Greeting.kt").writeText("fun Greeting() = Text(stringResource(Res.string.hello))\n")
        file("features/greeting/presentation/src/commonTest/kotlin/GreetingTest.kt")
            .writeText("fun test() = onNodeWithText(\"Hello\").assertExists().also { Text(\"Hello\") }\n")

        val result = checkHardcodedStrings().build()

        assertEquals(TaskOutcome.SUCCESS, result.task(":checkHardcodedStrings")?.outcome)
    }

    private fun setUp() {
        file("settings.gradle.kts").writeText("rootProject.name = \"sample\"\n")
        copyVersionCatalogInto(project.root)
        file("build.gradle.kts").writeText("plugins { id(\"anikanso.quality\") }\n")
    }

    private fun file(path: String) = File(project.root, path).apply { parentFile.mkdirs() }

    private fun checkHardcodedStrings(): GradleRunner = GradleRunner.create()
        .withProjectDir(project.root)
        .withPluginClasspath()
        .withArguments("checkHardcodedStrings", "--configuration-cache", "--stacktrace")

    private companion object {
        const val SCREEN_FOLDER = "features/greeting/presentation/src/commonMain/kotlin/greeting"
    }
}
