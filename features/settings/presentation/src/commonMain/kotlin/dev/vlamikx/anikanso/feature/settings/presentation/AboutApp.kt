// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.settings.presentation

import dev.vlamikx.anikanso.core.common.BuildInfo
import dev.vlamikx.anikanso.core.navigation.percentEncoded
import dev.vlamikx.anikanso.feature.settings.domain.DeviceInfo
import dev.vlamikx.anikanso.feature.settings.domain.ReportedPlatform
import dev.zacsweers.metro.Inject

/** What About says of this build, and the bug report that starts with it. */
@Inject
internal class AboutApp(buildInfo: BuildInfo, private val deviceInfo: DeviceInfo) {

    /** Such as "1.2.0 (1002000)". */
    val version = "${buildInfo.versionName} (${buildInfo.versionCode})"

    /**
     * GitHub's bug form, with what the app knows filled in. The names are the ids of the fields in
     * `.github/ISSUE_TEMPLATE/bug_report.yml`. GitHub sees them once the page opens, and they are public only once the
     * user sends the form.
     */
    suspend fun bugReportUrl(): String {
        val device = deviceInfo.read()
        val fields = listOf(
            "version" to version,
            "platform" to device.platform.formValue,
            "device" to device.description,
        )
        return fields.joinToString(
            separator = "",
            prefix = "$SOURCE_CODE_URL/issues/new?template=bug_report.yml",
        ) { (id, value) ->
            "&$id=${value.percentEncoded()}"
        }
    }
}

/** How the form's dropdown spells the platform. GitHub ignores any other spelling. */
private val ReportedPlatform.formValue: String
    get() = when (this) {
        ReportedPlatform.Android -> "Android"
        ReportedPlatform.LinuxDesktop -> "Linux desktop"
    }

internal const val SOURCE_CODE_URL = "https://github.com/vlamikx-oss/AniKanso"

internal const val PRIVACY_POLICY_URL = "$SOURCE_CODE_URL/blob/main/PRIVACY.md"
