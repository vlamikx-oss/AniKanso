// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.app.shared

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds

class ProcessAgeTest {

    @Test
    fun `Linux's files give the age to a hundredth of a second`() {
        val stat = "4242 (Ani (Kanso) x) S 1 4242 4242 0 -1 4194304 900 0 0 0 12 3 0 0 20 0 30 0 123456 999 888 777"

        assertEquals(870.milliseconds, processAge(stat, uptime = "1235.43 9000.10\n"))
    }

    @Test
    fun `this process started a while ago`() {
        val age = processAge(Clock.System)

        assertTrue(age > Duration.ZERO && age < 12.hours, "$age")
    }
}
