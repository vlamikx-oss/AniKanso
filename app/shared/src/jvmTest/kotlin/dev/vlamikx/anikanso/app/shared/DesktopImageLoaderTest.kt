// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.app.shared

import coil3.PlatformContext
import dev.vlamikx.anikanso.core.common.AppDirs
import io.ktor.client.HttpClient
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.ExperimentalPathApi
import kotlin.io.path.deleteRecursively
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** The desktop's image loader, as the dependency graph builds it. */
class DesktopImageLoaderTest {

    private val home: Path = Files.createTempDirectory("anikanso-image-loader")

    private val appDirs = AppDirs(
        data = home.resolve("data"),
        config = home.resolve("config"),
        cache = home.resolve("cache"),
    )

    @OptIn(ExperimentalPathApi::class)
    @AfterTest
    fun deleteTheFolders() = home.deleteRecursively()

    @Test
    fun picturesAreKeptInTheAppsOwnCacheFolder() {
        assertEquals(appDirs.cache.resolve("images"), diskCache().directory.toNioPath())
    }

    @Test
    fun theFirstLaunchHasCoilsUsualCacheSize() {
        val twoPercentOfFreeSpace = home.toFile().freeSpace / 50

        // Other programs change the free space meanwhile, by far less than a megabyte's worth of cache in a test.
        val expected = twoPercentOfFreeSpace.coerceIn(10 * MEGABYTE, 250 * MEGABYTE)
        assertEquals(expected / MEGABYTE.toDouble(), diskCache().maxSize / MEGABYTE.toDouble(), absoluteTolerance = 1.0)
    }

    private fun diskCache() = assertNotNull(
        ImageLoaderBindings.provideImageLoaderFactory(
            httpClient = lazy<HttpClient> { error("No picture is loaded") },
            diskCacheSetup = PlatformImageBindings.provideDiskCacheSetup(appDirs),
        ).newImageLoader(PlatformContext.INSTANCE).diskCache,
    )
}

private const val MEGABYTE = 1024L * 1024
