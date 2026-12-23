// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.home.presentation

/**
 * The tags that tests and the smoke test's flow, `.maestro/smoke.yaml`, find this Feature's elements by, named
 * `<feature>-<element>`. No user sees them, so they aren't string resources.
 */
internal object TestTags {
    const val SCREEN = "home-screen"

    /** The login card, which only a Guest sees. */
    const val GUEST_CARD = "home-guest-card"
}
