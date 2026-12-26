// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.settings.domain

/**
 * What the app ships on this platform, and under which licences. The build writes it, and the Composition root, the
 * one module that sees every library, binds it (ADR-0076).
 */
fun interface ShippedLicences {

    suspend fun read(): LicenceDefinitions
}

/** [appLicence] is the text of AniKanso's own licence, and [libraries] AboutLibraries' JSON, each licence's text in it. */
data class LicenceDefinitions(val appLicence: String, val libraries: String)
