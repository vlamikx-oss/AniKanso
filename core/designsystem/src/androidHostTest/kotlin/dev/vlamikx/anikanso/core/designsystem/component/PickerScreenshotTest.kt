// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.designsystem.component

import dev.vlamikx.anikanso.core.testing.screenshot.ScreenshotTest
import dev.vlamikx.anikanso.core.testing.screenshot.captureFormFactors
import kotlin.test.Test

/** The picker of genres and tags, as the sheet of a phone and the dialog of every wider window. */
class PickerScreenshotTest : ScreenshotTest() {

    @Test
    fun genres() = captureFormFactors("GenreAndTagPicker_Genres") { GenrePickerPreview() }

    @Test
    fun tags() = captureFormFactors("GenreAndTagPicker_Tags") { TagPickerPreview() }

    @Test
    fun genresAlone() = captureFormFactors("GenreAndTagPicker_GenresAlone") { GenresAlonePickerPreview() }

    @Test
    fun loading() = captureFormFactors("GenreAndTagPicker_Loading") { LoadingPickerPreview() }
}
