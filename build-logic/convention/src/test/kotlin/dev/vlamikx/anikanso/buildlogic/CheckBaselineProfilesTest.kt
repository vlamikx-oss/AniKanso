// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.buildlogic

import org.gradle.api.GradleException
import org.gradle.kotlin.dsl.register
import org.gradle.testfixtures.ProjectBuilder
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CheckBaselineProfilesTest {
    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun `reads the app's classes from class lines and from signatures, and no library's`() {
        val profile = """
            Landroidx/compose/ui/Modifier;
            Ldev/vlamikx/anikanso/MainActivity;
            HSPLdev/vlamikx/anikanso/core/ui/A;-><init>(Ldev/vlamikx/anikanso/core/ui/B;I)Ldev/vlamikx/anikanso/core/ui/C;
            PLkotlin/Lazy;->getValue()Ljava/lang/Object;
        """.trimIndent()

        assertEquals(
            setOf("MainActivity", "core/ui/A", "core/ui/B", "core/ui/C").map { "dev/vlamikx/anikanso/$it" }.toSet(),
            appClassesOfProfile(profile),
        )
    }

    @Test
    fun `a class that D8 makes counts as the one it is made from`() {
        val profile = "HSPLdev/vlamikx/anikanso/AppKt$\$ExternalSyntheticLambda12;->invoke()Ljava/lang/Object;"

        assertEquals(setOf("dev/vlamikx/anikanso/AppKt"), appClassesOfProfile(profile))
    }

    @Test
    fun `passes a profile whose classes are all there`() {
        assertNull(baselineProfileViolation("p.txt", "Ldev/vlamikx/anikanso/A;", setOf("dev/vlamikx/anikanso/A")))
    }

    @Test
    fun `names the file and the first classes that are gone`() {
        val profile = (10..21).joinToString("\n") { "Ldev/vlamikx/anikanso/Gone$it;" }

        val message = baselineProfileViolation("startup-prof.txt", profile, setOf("dev/vlamikx/anikanso/Gone10"))

        assertContains(
            checkNotNull(message),
            "[AF-RELEASE-11] the profile names 11 classes the release build doesn't have: dev/vlamikx/anikanso/Gone11, ",
        )
        assertContains(
            message,
            "Gone20 and more, at app/android/src/release/generated/baselineProfiles/startup-prof.txt. Fix: ",
        )
        assertFalse("Gone21" in message)
        assertContains(message, "Why: docs/adr/0077-performance-budget.md")
    }

    @Test
    fun `the task finds the classes in JARs and in folders`() {
        val task = task("Ldev/vlamikx/anikanso/InJar;\nLdev/vlamikx/anikanso/ui/InFolder;\n")

        task.check()

        assertTrue(task.report.get().asFile.exists())
    }

    @Test
    fun `the task fails on a class that is in neither`() {
        val task = task("Ldev/vlamikx/anikanso/InJar;\nLdev/vlamikx/anikanso/Renamed;\n")

        val message = assertFailsWith<GradleException> { task.check() }.message.orEmpty()

        assertContains(message, "names a class the release build doesn't have: dev/vlamikx/anikanso/Renamed, at")
        assertFalse(task.report.get().asFile.exists())
    }

    @Test
    fun `the task passes without a profile`() {
        val task = task(profile = null)

        task.check()

        assertContains(task.report.get().asFile.readText(), "0 profiles")
    }

    /** The check of [profile] against a build of two classes, one in a JAR and one in a folder. */
    private fun task(profile: String?): CheckBaselineProfilesTask {
        val jar = folder.newFile("classes.jar")
        ZipOutputStream(jar.outputStream()).use { it.putNextEntry(ZipEntry("dev/vlamikx/anikanso/InJar.class")) }
        val classes = folder.newFolder("classes")
        File(classes, "dev/vlamikx/anikanso/ui").mkdirs()
        File(classes, "dev/vlamikx/anikanso/ui/InFolder.class").writeText("")
        val project = ProjectBuilder.builder().withProjectDir(folder.newFolder("project")).build()
        return project.tasks.register<CheckBaselineProfilesTask>("check") {
            if (profile != null) profiles.from(folder.newFile("baseline-prof.txt").apply { writeText(profile) })
            jars.add(project.layout.file(project.provider { jar }))
            directories.add(project.layout.dir(project.provider { classes }))
            report.set(folder.root.resolve("report.txt"))
        }.get()
    }
}
