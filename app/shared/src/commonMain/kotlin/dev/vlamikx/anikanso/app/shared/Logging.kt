// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.app.shared

import co.touchlab.kermit.Logger
import co.touchlab.kermit.Severity
import dev.vlamikx.anikanso.core.common.BuildInfo

/**
 * Sets how much the app logs. A debug build logs everything, including each screen's state. Any other build logs
 * warnings and errors only, so what a user looks at never reaches the log (ADR-0018).
 *
 * Call it once, before the dependency graph is created.
 */
internal fun configureLogging(buildInfo: BuildInfo) {
    Logger.setMinSeverity(if (buildInfo.debug) Severity.Verbose else Severity.Warn)
}
