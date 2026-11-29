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

/** `checkLocales` in a throwaway project laid out like this one: an Android app and Compose modules. */
class CheckLocalesTest {
    @get:Rule
    val project = TemporaryFolder()

    @Test
    fun `passes when Android advertises exactly the translated locales`() {
        setUp()
        androidStrings("values-de")
        composeStrings("features/characters/presentation", "values-de")
        composeStrings("core/resources", "values-de")

        assertEquals(TaskOutcome.SUCCESS, checkLocales().build().task(":checkLocales")?.outcome)
    }

    @Test
    fun `fails when a locale is translated but Android doesn't advertise it`() {
        setUp()
        composeStrings("features/characters/presentation", "values-de")

        val output = checkLocales().buildAndFail().output

        assertContains(
            output,
            "[AF-L10N-01] Locale 'de' is translated, but Android doesn't advertise it, at " +
                "features/characters/presentation/src/commonMain/composeResources/values-de/strings.xml.",
        )
        assertContains(output, "Fix: add app/android/src/main/res/values-de/strings.xml")
    }

    @Test
    fun `fails when Android advertises a locale that nothing translates`() {
        setUp()
        androidStrings("values-pt-rBR")

        val output = checkLocales().buildAndFail().output

        assertContains(
            output,
            "[AF-L10N-01] Android advertises locale 'pt-BR', but no module's Compose resources are translated into " +
                "it, at app/android/src/main/res/values-pt-rBR/strings.xml.",
        )
        assertContains(output, "Fix: add src/commonMain/composeResources/values-pt-rBR/strings.xml")
    }

    @Test
    fun `ignores qualifiers that aren't a locale, and test resources`() {
        setUp()
        composeStrings("core/resources", "values-dark")
        composeStrings("core/resources", "values-de", sourceSet = "commonTest")
        androidStrings("values-night")
        androidStrings("values-v31")

        assertEquals(TaskOutcome.SUCCESS, checkLocales().build().task(":checkLocales")?.outcome)
    }

    private fun setUp() {
        file("settings.gradle.kts").writeText("rootProject.name = \"sample\"\n")
        copyVersionCatalogInto(project.root)
        file("build.gradle.kts").writeText("plugins { id(\"anikanso.quality\") }\n")
        androidStrings("values")
        composeStrings("features/characters/presentation", "values")
        composeStrings("core/resources", "values")
    }

    private fun androidStrings(folder: String) = strings("app/android/src/main/res/$folder")

    private fun composeStrings(module: String, folder: String, sourceSet: String = "commonMain") =
        strings("$module/src/$sourceSet/composeResources/$folder")

    private fun strings(folder: String) = file("$folder/strings.xml").writeText("<resources />\n")

    private fun file(path: String) = File(project.root, path).apply { parentFile.mkdirs() }

    private fun checkLocales(): GradleRunner = GradleRunner.create()
        .withProjectDir(project.root)
        .withPluginClasspath()
        .withArguments("checkLocales", "--configuration-cache", "--stacktrace")
}
