// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.designsystem.component

import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import dev.vlamikx.anikanso.core.designsystem.preview.AniKansoPreview
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class LabeledValuesTest {

    @Test
    fun eachPartOfAValueOpensItsOwn() = runComposeUiTest {
        val names = listOf("Harbour", "Lamplight", "Seven Tides")
        val opened = mutableListOf<String>()
        setContent {
            AniKansoPreview {
                LabeledValues(
                    persistentListOf(
                        LabeledValue("Producers", names.map { ValuePart(it) { opened += it } }.toImmutableList()),
                        LabeledValue("Format", "TV"),
                    ),
                )
            }
        }

        names.forEach { onNodeWithText(it).performClick() }

        assertEquals(names, opened)
        onNodeWithText("TV").assertHasNoClickAction()
    }

    @Test
    fun aLongValueBreaksInItsColumn() = runComposeUiTest {
        val long = "Episode 7 airs on the seventeenth of January at noon"
        setContent {
            AniKansoPreview {
                val rows = persistentListOf(LabeledValue("Next", long), LabeledValue("Studio", "$long too") {})
                LabeledValues(rows, Modifier.width(200.dp))
            }
        }

        val first = onNodeWithText(long).getUnclippedBoundsInRoot()
        val second = onNodeWithText("$long too").getUnclippedBoundsInRoot()
        assertTrue(first.right <= 200.dp && second.right <= 200.dp)
        assertTrue(first.bottom - first.top > 30.dp && second.top >= first.bottom)
    }

    @Test
    fun partsThatDoNotFitGoOnBelow() = runComposeUiTest {
        val names = listOf("Harbour Pictures", "Lamplight Music", "Seven Tides")
        setContent {
            AniKansoPreview {
                val rows = persistentListOf(
                    LabeledValue("Producers", names.map { ValuePart(it) {} }.toImmutableList()),
                    LabeledValue("Format", "TV"),
                )
                LabeledValues(rows, Modifier.width(320.dp))
            }
        }

        val bottoms = (names + "TV").map { onNodeWithText(it).assertIsDisplayed().getUnclippedBoundsInRoot().bottom }
        assertEquals(bottoms.sorted(), bottoms)
        assertTrue(bottoms[2] > bottoms[0] && bottoms[3] > bottoms[2])
    }
}
