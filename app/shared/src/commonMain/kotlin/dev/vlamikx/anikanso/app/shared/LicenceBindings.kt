// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.app.shared

import dev.vlamikx.anikanso.app.shared.generated.resources.Res
import dev.vlamikx.anikanso.feature.settings.domain.LicenceDefinitions
import dev.vlamikx.anikanso.feature.settings.domain.ShippedLicences
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides

/**
 * Gives the licences list what the build wrote for it. Each platform has its own two files under the same names, which
 * `anikanso.licences` puts into its Compose resources (ADR-0076).
 */
@ContributesTo(AppScope::class)
@BindingContainer
object LicenceBindings {

    @Provides
    fun provideShippedLicences(): ShippedLicences = ShippedLicences {
        LicenceDefinitions(
            appLicence = Res.readBytes("files/app-licence.txt").decodeToString(),
            libraries = Res.readBytes("files/libraries.json").decodeToString(),
        )
    }
}
