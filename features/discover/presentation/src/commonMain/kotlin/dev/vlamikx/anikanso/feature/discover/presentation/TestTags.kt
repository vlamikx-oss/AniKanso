// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.discover.presentation

/**
 * The tags that tests and the smoke test's flow, `.maestro/smoke.yaml`, find this Feature's elements by, named
 * `<feature>-<element>`. No user sees them, so they aren't string resources.
 */
internal object TestTags {
    const val SCREEN = "discover-screen"

    /** Each poster in a row of the landing, once the row has loaded. */
    const val CHART_CARD = "discover-chart-card"

    const val CHART_SCREEN = "discover-chart-screen"

    /** Each title of a whole Chart. */
    const val CHART_TITLE = "discover-chart-title"
}
