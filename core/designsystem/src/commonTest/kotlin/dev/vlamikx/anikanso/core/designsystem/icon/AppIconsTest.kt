// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.designsystem.icon

import dev.vlamikx.anikanso.core.designsystem.generated.resources.Res
import dev.vlamikx.anikanso.core.designsystem.generated.resources.allDrawableResources
import kotlin.test.Test
import kotlin.test.assertEquals

class AppIconsTest {

    @Test
    fun onlyHidingATokenSharesItsSymbolWithAnotherMeaning() {
        val shared = AppIcons.entries.groupBy { it.outlined }.values.filter { it.size > 1 }

        assertEquals(listOf(listOf(AppIcons.Hide, AppIcons.HideToken)), shared)
    }

    @Test
    fun theTwoStylesOfAnIconAreTheTwoFilesOfOneSymbol() {
        val names = Res.allDrawableResources.entries.associate { (name, resource) -> resource to name }

        AppIcons.entries.forEach { icon ->
            assertEquals("${names[icon.outlined]}_fill", names[icon.filled], "The filled style of $icon")
        }
    }
}
