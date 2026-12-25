// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.buildlogic

import org.gradle.testkit.runner.GradleRunner
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import java.io.File
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals

/** What `anikanso.test.jvm` makes of a test JVM that crashes or stands still, in a throwaway project. */
class TestJvmTest {
    @get:Rule
    val project = TemporaryFolder()

    private val reports get() = File(project.root, "build/reports/crashes")

    @Test
    fun `a crash fails the task and leaves a report named after it`() {
        val output = run(CRASH).buildAndFail().output

        assertContains(output, "Execution failed for task ':test'")
        assertContains(crashReport(reports), "SampleTest.test()")
    }

    @Test
    fun `the reports go to the folder that the environment names`() {
        val elsewhere = File(project.root, "else where")

        run(CRASH, "ANIKANSO_CRASH_REPORTS" to elsewhere.path).buildAndFail()

        assertContains(crashReport(elsewhere), "SampleTest.test()")
    }

    @Test
    fun `on CI a test task has a limit, elsewhere it has none`() {
        assertContains(run(PASS, "CI" to "true").build().output, "limit: PT10M")
        assertContains(run(PASS).build().output, "limit: null")
    }

    @Test
    fun `a JVM that ignores the end of its time is killed`() {
        // SIGSTOP and SIGTERM, which a stopped process never handles, are not on Windows. CI runs this on Linux.
        assumeTrue(System.getProperty("os.name") == "Linux")

        val output = run(STOP, timeout = "Duration.ofSeconds(5)").buildAndFail().output

        assertContains(output, "of :test didn't end at the task's timeout. Killing it.")
        assertContains(output, "Timeout has been exceeded")
    }

    private fun crashReport(folder: File): String {
        val files = folder.listFiles().orEmpty()
        assertEquals(1, files.size, "crash reports in $folder: ${files.toList()}")
        assertContains(files.single().name, Regex("""^hs_err_test_\d+\.log$"""))
        return files.single().readText()
    }

    private fun run(test: String, vararg environment: Pair<String, String>, timeout: String? = null): GradleRunner {
        file("settings.gradle.kts").writeText("rootProject.name = \"sample\"\n")
        // The JUnit that runs this test, so the build downloads nothing.
        val junit = System.getProperty("java.class.path").split(File.pathSeparator)
            .filter { File(it).name.startsWith("junit-4") || File(it).name.startsWith("hamcrest") }
            .joinToString { "\"${File(it).invariantSeparatorsPath}\"" }
        file("build.gradle.kts").writeText(
            """
            import java.time.Duration
            plugins {
                java
                id("anikanso.test.jvm")
            }
            dependencies { testImplementation(files($junit)) }
            tasks.test {
                useJUnit()
                ${timeout?.let { "timeout = $it" }.orEmpty()}
                val limit = timeout
                doLast { println("limit: " + limit.orNull) }
            }
            """.trimIndent(),
        )
        file("src/test/java/SampleTest.java").writeText(
            "public class SampleTest { @org.junit.Test public void test() throws Exception { $test } }\n",
        )
        return GradleRunner.create()
            .withProjectDir(project.root)
            .withPluginClasspath()
            .withEnvironment(System.getenv() - "CI" - "ANIKANSO_CRASH_REPORTS" + environment)
            .withArguments("test", "--rerun", "--configuration-cache")
    }

    private fun file(path: String) = File(project.root, path).apply { parentFile.mkdirs() }

    private companion object {
        const val PASS = ""

        /** Writes to address 0. */
        const val CRASH =
            "var unsafe = sun.misc.Unsafe.class.getDeclaredField(\"theUnsafe\"); unsafe.setAccessible(true);" +
                "((sun.misc.Unsafe) unsafe.get(null)).putLong(0L, 0L);"

        /** Stands in for a JVM that got stuck in its crash handler. */
        const val STOP =
            "new ProcessBuilder(\"kill\", \"-STOP\", \"\" + ProcessHandle.current().pid()).start().waitFor();" +
                "Thread.sleep(600_000);"
    }
}
