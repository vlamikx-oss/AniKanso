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

/** Which AniList client and which links each app build gets, in a throwaway project with the two apps' plugins. */
class AppLinksTest {
    @get:Rule
    val project = TemporaryFolder()

    @Test
    fun `each build gets its own client, and Android's debug build its own scheme`() {
        setUp()

        assertEquals(
            listOf(
                "debug anikanso-debug 60911 app auth",
                "release anikanso 59839 app auth",
                "desktop -Danikanso.anilist.desktopClientId=59840",
            ),
            links(),
        )
    }

    @Test
    fun `-P overrides a client`() {
        setUp()

        assertEquals(
            listOf(
                "debug anikanso-debug 2 app auth",
                "release anikanso 1 app auth",
                "desktop -Danikanso.anilist.desktopClientId=3",
            ),
            links(
                "-Panikanso.anilist.androidClientId=1",
                "-Panikanso.anilist.androidDebugClientId=2",
                "-Panikanso.anilist.desktopClientId=3",
            ),
        )
    }

    @Test
    fun `a client that isn't an ID fails the build and says what to set`() {
        setUp()

        val output = runner("-Panikanso.anilist.desktopClientId=").buildAndFail().output

        assertContains(output, "Fix: set it in gradle.properties or with -Panikanso.anilist.desktopClientId=<ID>")
    }

    /** What the builds got, one line each. */
    private fun links(vararg arguments: String): List<String> =
        runner(*arguments).build().output.lines().filter { it.startsWith(PREFIX) }.map { it.removePrefix(PREFIX) }

    private fun runner(vararg arguments: String): GradleRunner = GradleRunner.create()
        .withProjectDir(project.root)
        .withPluginClasspath()
        .withArguments("help", "--quiet", "--stacktrace", *arguments)

    private fun setUp() {
        copyVersionCatalogInto(project.root)
        file("settings.gradle.kts").writeText(
            """
            rootProject.name = "sample"
            include(":app:android", ":app:desktop")
            """.trimIndent(),
        )
        // The repository's own, with the real IDs.
        val properties = File(checkNotNull(System.getProperty("anikanso.gradleProperties")))
        file("gradle.properties").writeText(
            properties.readLines().filter { it.startsWith("anikanso.") }.joinToString("\n"),
        )
        file("fastlane/metadata/android/en-US/short_description.txt").writeText("A sample.\n")
        file("version.properties").writeText("versionName=0.1.0\nversionCode=1000\n")
        file("app/android/src/main/res/resources.properties").writeText("unqualifiedResLocale=en-US\n")
        file("app/android/build.gradle.kts").writeText(
            """
            plugins { id("anikanso.android.application") }
            androidComponents.finalizeDsl { android ->
                for (name in listOf("debug", "release")) {
                    val type = android.buildTypes.getByName(name)
                    val fields = (type as com.android.build.gradle.internal.dsl.BuildType).buildConfigFields
                    val links = listOf("DEEP_LINK_SCHEME", "ANILIST_CLIENT_ID").map { fields.getValue(it).value.trim('"') }
                    check(type.manifestPlaceholders["deepLinkScheme"] == links.first())
                    val hosts = listOf("deepLinkHost", "loginHost").map { android.defaultConfig.manifestPlaceholders[it] }
                    println("$PREFIX${'$'}name ${'$'}{(links + hosts).joinToString(" ")}")
                }
            }
            """.trimIndent(),
        )
        file("app/desktop/build.gradle.kts").writeText(
            """
            plugins { id("anikanso.desktop.application") }
            val desktop = (compose as ExtensionAware).extensions.getByName("desktop")
            val arguments = (desktop as org.jetbrains.compose.desktop.DesktopExtension).application.jvmArgs
            println("$PREFIX" + "desktop " + arguments.single { "anilist" in it })
            """.trimIndent(),
        )
    }

    private fun file(path: String) = File(project.root, path).apply { parentFile.mkdirs() }

    private companion object {
        const val PREFIX = "links: "
    }
}
