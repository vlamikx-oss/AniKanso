// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.designsystem.component

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.designsystem.theme.ColorSource
import kotlin.test.Test
import kotlin.test.assertEquals

class ScreenScaffoldTest {

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun tabReachesTheTopBarBeforeTheContent() = runComposeUiTest {
        val clicked = mutableListOf<String>()
        setContent {
            AniKansoTheme(colorSource = ColorSource.Vermilion) {
                ScreenScaffold(topBar = { Button(onClick = { clicked += "top bar" }) { Text("Top bar") } }) { padding ->
                    Button(onClick = { clicked += "content" }, modifier = Modifier.padding(padding)) { Text("Content") }
                }
            }
        }

        onRoot().performKeyInput {
            pressKey(Key.Tab)
            pressKey(Key.Enter)
            pressKey(Key.Tab)
            pressKey(Key.Enter)
        }

        assertEquals(listOf("top bar", "content"), clicked)
    }
}
