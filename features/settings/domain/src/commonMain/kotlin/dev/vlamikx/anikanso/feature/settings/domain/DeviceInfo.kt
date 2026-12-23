// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.settings.domain

/** Finds out where the app runs, for a bug report. Each platform has its own way, which the Composition root binds. */
fun interface DeviceInfo {

    suspend fun read(): ReportedDevice
}

/** Where the app runs. [description] is a line for people, such as "Google Pixel 8, Android 16". */
data class ReportedDevice(val platform: ReportedPlatform, val description: String)

/** The platforms the app is released for. */
enum class ReportedPlatform { Android, LinuxDesktop }
