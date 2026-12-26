// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.settings.presentation

/**
 * The tags that tests and the smoke test's flow, `.maestro/smoke.yaml`, find this Feature's elements by, named
 * `<feature>-<element>`. No user sees them, so they aren't string resources.
 */
internal object TestTags {
    const val SCREEN = "settings-screen"

    /** The row of About that opens the licences list. */
    const val OPEN_LICENCES = "settings-open-licences"
    const val LICENCES_SCREEN = "settings-licences-screen"
    const val LICENCES_LIST = "settings-licences-list"
}
