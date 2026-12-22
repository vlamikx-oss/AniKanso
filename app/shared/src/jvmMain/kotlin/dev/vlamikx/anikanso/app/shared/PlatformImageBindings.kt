// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.app.shared

import coil3.disk.DiskCache
import coil3.disk.directory
import dev.vlamikx.anikanso.core.common.AppDirs
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import java.nio.file.Files

/**
 * On the desktop the pictures are kept in the app's own cache folder. Coil's default is a folder in `/tmp` that every
 * app with Coil shares and a reboot wipes (ADR-0077).
 */
@ContributesTo(AppScope::class)
@BindingContainer
object PlatformImageBindings {

    @Provides
    fun provideDiskCacheSetup(appDirs: AppDirs): DiskCacheSetup = DiskCacheSetup { builder ->
        // Runs for the first picture, on a background thread.
        builder.diskCache {
            // Coil sizes the cache by the free space of its folder, which is 0 for a folder that doesn't exist.
            val folder = Files.createDirectories(appDirs.cache.resolve(FOLDER_NAME))
            DiskCache.Builder().directory(folder.toFile()).build()
        }
    }
}

private const val FOLDER_NAME = "images"
