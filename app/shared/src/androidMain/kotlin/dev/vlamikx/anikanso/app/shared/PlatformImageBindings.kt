// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.app.shared

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides

/** On Android Coil's default place is right: the app's own cache folder. */
@ContributesTo(AppScope::class)
@BindingContainer
object PlatformImageBindings {

    @Provides
    fun provideDiskCacheSetup(): DiskCacheSetup = DiskCacheSetup {}
}
