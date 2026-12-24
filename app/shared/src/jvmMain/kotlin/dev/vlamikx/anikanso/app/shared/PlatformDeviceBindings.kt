// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.app.shared

import dev.vlamikx.anikanso.core.common.DispatcherProvider
import dev.vlamikx.anikanso.feature.settings.domain.DeviceInfo
import dev.vlamikx.anikanso.feature.settings.domain.ReportedDevice
import dev.vlamikx.anikanso.feature.settings.domain.ReportedPlatform
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import kotlinx.coroutines.withContext
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path

/** On Linux a file names the distribution, and the environment the desktop. */
@ContributesTo(AppScope::class)
@BindingContainer
object PlatformDeviceBindings {

    @Provides
    fun provideDeviceInfo(dispatchers: DispatcherProvider): DeviceInfo = DeviceInfo {
        val osRelease = withContext(dispatchers.io) { readOsRelease(OsReleaseFiles) }
        ReportedDevice(
            platform = ReportedPlatform.LinuxDesktop,
            description = desktopDevice(osRelease, systemName = System.getProperty("os.name"), env = System::getenv),
        )
    }
}

/** Where a distribution describes itself. The second is for a system without the first. */
private val OsReleaseFiles = listOf(Path.of("/etc/os-release"), Path.of("/usr/lib/os-release"))

/** The text of the first of [files] that can be read, or null, as on a developer's Windows or macOS. */
internal fun readOsRelease(files: List<Path>): String? = files.firstNotNullOfOrNull { file ->
    try {
        Files.readString(file)
    } catch (_: IOException) {
        null
    }
}

/**
 * The distribution, the desktop and the kind of session, such as "Fedora Linux 43 (Workstation Edition), GNOME,
 * Wayland". What the system doesn't say is left out, and [systemName] stands for a distribution without a name.
 */
internal fun desktopDevice(osRelease: String?, systemName: String, env: (String) -> String?): String = listOfNotNull(
    osRelease?.let(::prettyName) ?: systemName,
    env("XDG_CURRENT_DESKTOP")?.ifBlank { null },
    // The app itself always runs through XWayland, so only the variable tells (ADR-0048).
    when (env("XDG_SESSION_TYPE")) {
        "x11" -> "X11"
        "wayland" -> "Wayland"
        else -> null
    },
).joinToString()

/** `PRETTY_NAME` of an os-release file, whose values are quoted and escaped as a shell's are. */
private fun prettyName(osRelease: String): String? = osRelease.lineSequence()
    .map(String::trim)
    .lastOrNull { it.startsWith(PRETTY_NAME) }
    ?.removePrefix(PRETTY_NAME)
    ?.let { value -> value.firstOrNull { it in "\"'" }?.let { value.removeSurrounding(it.toString()) } ?: value }
    ?.replace(Escaped, "$1")
    ?.ifBlank { null }

private const val PRETTY_NAME = "PRETTY_NAME="

private val Escaped = Regex("""\\(.)""")
