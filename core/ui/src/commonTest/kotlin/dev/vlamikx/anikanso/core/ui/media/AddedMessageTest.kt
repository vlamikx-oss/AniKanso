// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.ui.media

import androidx.compose.material3.Text
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import dev.vlamikx.anikanso.core.resources.generated.resources.Res
import dev.vlamikx.anikanso.core.resources.generated.resources.entry_status_watching
import dev.vlamikx.anikanso.core.ui.words
import kotlinx.coroutines.Job
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class AddedMessageTest {

    private val offer = Job()
    private var undone = 0
    private val message = addedMessage("Harbour Lights", Res.string.entry_status_watching, offer) { undone++ }

    @Test
    fun itSaysTheStatusInTheUsersLanguage() = runComposeUiTest {
        setContent { Text(message.text.words()) }

        onNodeWithText("Added Harbour Lights to Watching").assertExists()
    }

    @Test
    fun theOfferEndsWithTheUndoOrWithTheMessage() {
        message.onDismiss()
        assertEquals(false, offer.isActive)
        assertEquals(0, undone)

        message.action?.run()
        assertEquals(1, undone)
    }
}
