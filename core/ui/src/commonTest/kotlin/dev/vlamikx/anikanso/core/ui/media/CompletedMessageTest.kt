// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.ui.media

import dev.vlamikx.anikanso.core.resources.generated.resources.Res
import dev.vlamikx.anikanso.core.resources.generated.resources.completed_title
import dev.vlamikx.anikanso.core.ui.MessageText
import kotlin.test.Test
import kotlin.test.assertEquals

class CompletedMessageTest {

    @Test
    fun onlyAnUnscoredTitleCanBeRated() {
        for ((scored, timesRated) in listOf(false to 1, true to 0)) {
            var rated = 0
            val message = completedMessage("Harbour Lights", scored, onRate = { rated++ })

            message.action?.run()

            assertEquals(MessageText.Plain(Res.string.completed_title, listOf("Harbour Lights")), message.text)
            assertEquals(timesRated, rated)
        }
    }
}
