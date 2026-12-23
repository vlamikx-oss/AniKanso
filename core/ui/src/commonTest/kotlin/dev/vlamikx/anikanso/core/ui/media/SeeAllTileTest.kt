// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.ui.media

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import dev.vlamikx.anikanso.core.designsystem.preview.AniKansoPreview
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class SeeAllTileTest {

    @Test
    fun aClickOpensTheList() = runComposeUiTest {
        var clicks = 0
        setContent { AniKansoPreview { SeeAllTile(onClick = { clicks++ }) } }

        onNodeWithText("See all").performClick()

        assertEquals(1, clicks)
    }
}
