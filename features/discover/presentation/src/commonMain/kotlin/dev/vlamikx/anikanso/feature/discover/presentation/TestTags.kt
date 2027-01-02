// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.discover.presentation

/**
 * The tags that tests, the smoke test's flow, `.maestro/smoke.yaml`, and the journeys of `:baselineprofile` find this
 * Feature's elements by, named `<feature>-<element>`. No user sees them, so they aren't string resources.
 */
internal object TestTags {
    const val SCREEN = "discover-screen"

    /** The posters of a row of the landing, which scroll sideways. */
    const val ROW = "discover-row"

    /** The button over a row that opens the whole Chart or Season. */
    const val SEE_ALL = "discover-see-all"

    /** Each poster in a row of the landing, once the row has loaded. */
    const val CHART_CARD = "discover-chart-card"

    const val CHART_SCREEN = "discover-chart-screen"

    /** Each title of a whole Chart, or of a Season. */
    const val CHART_TITLE = "discover-chart-title"

    const val SEASONAL_SCREEN = "discover-seasonal-screen"

    /** Where any Season can be picked. */
    const val SEASON_DIALOG = "discover-season-dialog"

    /** The field on the landing that opens the search. */
    const val OPEN_SEARCH = "discover-open-search"

    const val SEARCH_SCREEN = "discover-search-screen"
    const val SEARCH_FIELD = "discover-search-field"

    /** The chips that filter and sort anime and manga. */
    const val SEARCH_FILTERS = "discover-search-filters"

    /** Each result of a search. */
    const val SEARCH_RESULT = "discover-search-result"
}
