// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.app.shared

import kotlin.test.Test
import kotlin.test.assertEquals

class AndroidDeviceTest {

    @Test
    fun namesTheMakerTheModelAndTheRelease() {
        assertEquals("samsung SM-S936B, Android 16", androidDevice("samsung", "SM-S936B", "16"))
    }
}
