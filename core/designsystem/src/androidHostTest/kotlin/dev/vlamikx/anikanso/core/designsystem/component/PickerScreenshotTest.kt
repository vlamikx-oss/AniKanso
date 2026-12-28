// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.designsystem.component

import dev.vlamikx.anikanso.core.testing.screenshot.ScreenshotTest
import dev.vlamikx.anikanso.core.testing.screenshot.captureFormFactors
import kotlin.test.Test

/** The picker of a day, and that of genres and tags: the sheet of a phone and the dialog of every wider window. */
class PickerScreenshotTest : ScreenshotTest() {

    @Test
    fun day() = captureFormFactors("DayPicker") { DayPickerPreview() }

    @Test
    fun genres() = captureFormFactors("GenreAndTagPicker_Genres") { GenrePickerPreview() }

    @Test
    fun tags() = captureFormFactors("GenreAndTagPicker_Tags") { TagPickerPreview() }

    @Test
    fun genresAlone() = captureFormFactors("GenreAndTagPicker_GenresAlone") { GenresAlonePickerPreview() }

    @Test
    fun loading() = captureFormFactors("GenreAndTagPicker_Loading") { LoadingPickerPreview() }
}
