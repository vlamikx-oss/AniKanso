// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.presentation

import androidx.compose.runtime.Composable
import dev.vlamikx.anikanso.core.designsystem.preview.FormFactor
import dev.vlamikx.anikanso.core.designsystem.preview.FormFactorVariant
import dev.vlamikx.anikanso.core.testing.screenshot.ScreenshotTest
import dev.vlamikx.anikanso.core.testing.screenshot.WithTestCover
import dev.vlamikx.anikanso.core.testing.screenshot.captureFormFactors
import kotlin.test.Test

/** The edit sheet in each of its states, in every window of the form-factor matrix. */
class EditEntryScreenshotTest : ScreenshotTest() {

    @Test
    fun inTheLibrary() = capture("EditEntryScreen") { EditEntryScreenPreview() }

    @Test
    fun rewatching() = capture("EditEntryScreen_Rewatching") { EditEntryRewatchingPreview() }

    @Test
    fun manga() = capture("EditEntryScreen_Manga") { EditEntryMangaPreview() }

    @Test
    fun customLists() = capture("EditEntryScreen_Lists") { EditEntryListsPreview() }

    @Test
    fun hidden() = capture("EditEntryScreen_Hidden") { EditEntryHiddenPreview() }

    @Test
    fun privateEntry() = capture("EditEntryScreen_Private") { EditEntryPrivatePreview() }

    @Test
    fun onANarrowPhone() = captureFormFactors(
        name = "EditEntryScreen_Narrow",
        variants = listOf(FormFactorVariant(FormFactor.Phone, dark = false, fontScale = 1f)),
        inspectionMode = true,
    ) { WithTestCover { EditEntryNarrowPreview() } }

    @Test
    fun add() = capture("EditEntryScreen_Add") { EditEntryAddPreview() }

    @Test
    fun scoreControls() = capture("ScoreControls") { ScoreControlsPreview() }

    @Test
    fun scoreControlsUnscored() = capture("ScoreControls_Unscored") { ScoreControlsUnscoredPreview() }

    @Test
    fun advancedScores() = capture("EditEntryScreen_AdvancedScores") { AdvancedScoresPreview() }

    @Test
    fun advancedScoresOutOf100() = capture("EditEntryScreen_AdvancedScoresOutOf100") { AdvancedScoresOutOf100Preview() }

    @Test
    fun loading() = capture("EditEntryScreen_Loading") { EditEntryLoadingPreview() }

    @Test
    fun waiting() = capture("EditEntryScreen_Waiting") { EditEntryWaitingPreview() }

    @Test
    fun failed() = capture("EditEntryScreen_Failed") { EditEntryFailedPreview() }

    @Test
    fun adultHidden() = capture("EditEntryScreen_AdultHidden") { EditEntryAdultHiddenPreview() }

    @Test
    fun guest() = capture("EditEntryScreen_Guest") { EditEntryGuestPreview() }

    private fun capture(name: String, preview: @Composable () -> Unit) =
        captureFormFactors(name, inspectionMode = true) { WithTestCover(preview) }
}
