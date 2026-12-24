// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.settings.presentation

import dev.vlamikx.anikanso.feature.settings.domain.ReportedDevice
import dev.vlamikx.anikanso.feature.settings.domain.ReportedPlatform
import kotlinx.coroutines.test.runTest
import java.io.File
import java.net.URI
import java.net.URLDecoder
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals

/** The link of "Report a problem" against the form it opens, which GitHub fills in only where the names match. */
class BugReportFormTest {

    private val form = File(checkNotNull(System.getProperty("anikanso.bugReportForm")) { "Run through Gradle." })

    /** The fields of the form by their ids. */
    private val fields = form.readText().split(Regex("""(?m)^ {2}- type: """)).drop(1)
        .mapNotNull { field -> Regex("""(?m)^ {4}id: (.+)$""").find(field)?.let { it.groupValues[1].trim() to field } }
        .toMap()

    @Test
    fun theLinkFillsInTheFormOnBothPlatforms() = runTest {
        val devices = mapOf(
            ReportedDevice(ReportedPlatform.Android, "Google Pixel 8, Android 16") to "Android",
            ReportedDevice(ReportedPlatform.LinuxDesktop, "Kanso & Söhne #1 100% OS+, GNOME, Wayland") to
                "Linux desktop",
        )
        assertEquals(ReportedPlatform.entries, devices.keys.map { it.platform })
        for ((device, platform) in devices) {
            val url = URI(aboutApp(device).urlOf(AboutLink.ReportProblem))

            assertEquals("https://github.com/vlamikx-oss/AniKanso/issues/new", "$url".substringBefore('?'))
            val expected = mapOf(
                "template" to form.name,
                "version" to "1.2.0 (1002000)",
                "platform" to platform,
                "device" to device.description,
            )
            assertEquals(expected, url.parameters())
            for (id in expected.keys - "template") assertContains(fields.keys, id)
            assertContains(fields.getValue("platform").options(), platform)
        }
    }

    private fun URI.parameters() = rawQuery.split('&').associate { parameter ->
        val (name, value) = parameter.split('=')
        name to URLDecoder.decode(value, Charsets.UTF_8)
    }

    private fun String.options() = substringAfter("options:").lineSequence().drop(1)
        .map(String::trim).takeWhile { it.startsWith("- ") }.map { it.removePrefix("- ") }.toList()
}
