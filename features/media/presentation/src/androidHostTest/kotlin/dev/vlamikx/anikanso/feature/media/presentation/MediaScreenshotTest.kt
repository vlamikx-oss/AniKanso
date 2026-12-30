// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.media.presentation

import androidx.compose.runtime.Composable
import dev.vlamikx.anikanso.core.testing.screenshot.ScreenshotTest
import dev.vlamikx.anikanso.core.testing.screenshot.WithTestCover
import dev.vlamikx.anikanso.core.testing.screenshot.captureFormFactors
import kotlin.test.Test

/** Media details in each of its states, in every window of the form-factor matrix. */
class MediaScreenshotTest : ScreenshotTest() {

    @Test
    fun loaded() = capture("MediaScreen") { MediaScreenPreview() }

    @Test
    fun pureBlack() = capture("MediaScreen_PureBlack") { MediaPureBlackPreview() }

    @Test
    fun sparse() = capture("MediaScreen_Sparse") { MediaSparsePreview() }

    @Test
    fun blurred() = capture("MediaScreen_Blurred") { MediaBlurredPreview() }

    @Test
    fun revealed() = capture("MediaScreen_Revealed") { MediaRevealedPreview() }

    @Test
    fun cardOnly() = capture("MediaScreen_CardOnly") { MediaCardOnlyPreview() }

    @Test
    fun cardOnlyFailed() = capture("MediaScreen_CardOnlyFailed") { MediaCardOnlyFailedPreview() }

    @Test
    fun inLibrary() = capture("MediaScreen_InLibrary") { MediaInLibraryPreview() }

    @Test
    fun notInLibrary() = capture("MediaScreen_NotInLibrary") { MediaNotInLibraryPreview() }

    @Test
    fun guest() = capture("MediaScreen_Guest") { MediaGuestPreview() }

    @Test
    fun entryCard() = capture("EntryCard") { EntryCardPreview() }

    @Test
    fun entryCardMenu() = capture("EntryCard_Menu") { EntryCardMenuPreview() }

    @Test
    fun loading() = capture("MediaScreen_Loading") { MediaLoadingPreview() }

    @Test
    fun failed() = capture("MediaScreen_Failed") { MediaFailedPreview() }

    @Test
    fun notFound() = capture("MediaScreen_NotFound") { MediaNotFoundPreview() }

    @Test
    fun hiddenFromGuest() = capture("MediaScreen_HiddenFromGuest") { MediaHiddenFromGuestPreview() }

    @Test
    fun hiddenFromViewer() = capture("MediaScreen_HiddenFromViewer") { MediaHiddenFromViewerPreview() }

    @Test
    fun synopsis() = capture("SynopsisCard") { SynopsisPreview() }

    @Test
    fun synopsisUnfolded() = capture("SynopsisCard_Unfolded") { SynopsisUnfoldedPreview() }

    @Test
    fun info() = capture("InfoCard") { InfoPreview() }

    @Test
    fun infoUnfolded() = capture("InfoCard_Unfolded") { InfoUnfoldedPreview() }

    @Test
    fun tags() = capture("TagsCard") { TagsPreview() }

    @Test
    fun tagsUnfolded() = capture("TagsCard_Unfolded") { TagsUnfoldedPreview() }

    @Test
    fun barBelowTheBanner() = capture("BannerBar") { BannerBarPreview() }

    @Test
    fun links() = capture("LinksCard") { LinksPreview() }

    @Test
    fun lowerSections() = capture("LowerSections") { LowerSectionsPreview() }

    @Test
    fun lowerSectionsLoading() = capture("LowerSections_Loading") { LowerSectionsLoadingPreview() }

    @Test
    fun lowerSectionsFailed() = capture("LowerSections_Failed") { LowerSectionsFailedPreview() }

    @Test
    fun themeSongs() = capture("ThemeSongsCard") { ThemeSongsPreview() }

    @Test
    fun themeSongsUnfolded() = capture("ThemeSongsCard_Unfolded") { ThemeSongsUnfoldedPreview() }

    @Test
    fun stats() = capture("StatsCard") { StatsPreview() }

    @Test
    fun statsPureBlack() = capture("StatsCard_PureBlack") { StatsPureBlackPreview() }

    private fun capture(name: String, preview: @Composable () -> Unit) =
        captureFormFactors(name, inspectionMode = true) { WithTestCover(preview) }
}
