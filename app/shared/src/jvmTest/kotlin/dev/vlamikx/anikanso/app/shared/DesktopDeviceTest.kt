// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.app.shared

import java.nio.file.Files
import kotlin.io.path.deleteRecursively
import kotlin.io.path.writeText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** What a bug report from the Linux desktop says of the computer. */
class DesktopDeviceTest {

    private val gnomeOnWayland = mapOf("XDG_CURRENT_DESKTOP" to "ubuntu:GNOME", "XDG_SESSION_TYPE" to "wayland")

    @Test
    fun namesTheDistributionTheDesktopAndTheSession() {
        assertEquals("Ubuntu 26.04.1 LTS, ubuntu:GNOME, Wayland", device(UBUNTU, gnomeOnWayland))
        val kdeOnX11 = mapOf("XDG_CURRENT_DESKTOP" to "KDE", "XDG_SESSION_TYPE" to "x11")
        assertEquals("Ubuntu 26.04.1 LTS, KDE, X11", device(UBUNTU, kdeOnX11))
    }

    @Test
    fun leavesOutWhatTheSystemDoesNotSay() {
        assertEquals("Ubuntu 26.04.1 LTS, Wayland", device(UBUNTU, gnomeOnWayland - "XDG_CURRENT_DESKTOP"))
        assertEquals("Ubuntu 26.04.1 LTS, ubuntu:GNOME", device(UBUNTU, gnomeOnWayland - "XDG_SESSION_TYPE"))
        assertEquals(
            "Ubuntu 26.04.1 LTS",
            device(UBUNTU, mapOf("XDG_CURRENT_DESKTOP" to "", "XDG_SESSION_TYPE" to "tty")),
        )
        assertEquals("Linux, ubuntu:GNOME, Wayland", device(osRelease = null, gnomeOnWayland))
        assertEquals("Linux, ubuntu:GNOME, Wayland", device(osRelease = "ID=arch\nPRETTY_NAME=\"\"", gnomeOnWayland))
    }

    @Test
    fun readsEveryWayToQuoteTheName() {
        val names = mapOf(
            "PRETTY_NAME=Alpine" to "Alpine",
            "PRETTY_NAME='Arch Linux'" to "Arch Linux",
            "PRETTY_NAME=\"Ann's Linux\"" to "Ann's Linux",
            """PRETTY_NAME="The \"Best\" \$ OS"""" to "The \"Best\" $ OS",
        )
        for ((line, name) in names) assertEquals(name, device(line, emptyMap()), line)
    }

    @Test
    fun readsTheFirstFileThatIsThere() {
        val folder = Files.createTempDirectory("os-release")
        try {
            val missing = folder.resolve("etc")
            val present = folder.resolve("usr").apply { writeText("PRETTY_NAME=Second") }

            assertEquals("PRETTY_NAME=Second", readOsRelease(listOf(missing, present)))
            assertNull(readOsRelease(listOf(missing)))
        } finally {
            @OptIn(kotlin.io.path.ExperimentalPathApi::class)
            folder.deleteRecursively()
        }
    }

    private fun device(osRelease: String?, env: Map<String, String>) =
        desktopDevice(osRelease, systemName = "Linux", env = env::get)
}

private val UBUNTU = """
    PRETTY_NAME="Ubuntu 26.04.1 LTS"
    NAME="Ubuntu"
    ID=ubuntu
    HOME_URL="https://www.ubuntu.com/"
""".trimIndent()
