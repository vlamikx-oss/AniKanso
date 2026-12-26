// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.ui

import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals

class ClockByRegionTest {

    @Test
    fun theRegionSaysHowTheClockCounts() {
        // Taiwan names the part of the day without AM or PM, and French Canada has an "h" that is only a letter.
        val regions = mapOf("en-US" to false, "zh-TW" to false, "de-DE" to true, "cs-CZ" to true, "fr-CA" to true)
        for ((tag, is24Hour) in regions) assertEquals(is24Hour, uses24HourClock(Locale.forLanguageTag(tag)), tag)
    }
}
