// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.designsystem.component

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import kotlin.test.Test
import kotlin.test.assertEquals

class PictureZoomTest {

    /** The picture is as wide as the window, and half as high. */
    private val zoom = PictureZoom().apply {
        window = Size(100f, 200f)
        picture = Size(400f, 400f)
    }

    @Test
    fun whatIsUnderTheFingersStaysThere() {
        zoom.change(Offset(75f, 100f), Offset.Zero, times = 2f)

        assertEquals(2f, zoom.scale)
        assertEquals(Offset(-25f, 0f), zoom.offset)
    }

    @Test
    fun theEdgesNeverComeFurtherInThanTheWindow() {
        zoom.change(Offset(50f, 100f), Offset.Zero, times = 3f)
        zoom.change(Offset(50f, 100f), Offset(-1_000f, 1_000f), times = 1f)

        // 300 by 300 in 100 by 200.
        assertEquals(Offset(-100f, 50f), zoom.offset)
    }

    @Test
    fun itNeverGetsSmallerThanTheWindowOrTooLarge() {
        zoom.change(Offset(10f, 10f), Offset.Zero, times = 0.2f)
        assertEquals(1f to 0f, zoom.scale to zoom.offset.getDistance())

        zoom.change(Offset(50f, 100f), Offset.Zero, times = 100f)
        assertEquals(6f, zoom.scale)
    }

    @Test
    fun aDoubleTapZoomsInAndOutAgain() {
        zoom.toggle(Offset(90f, 100f))
        assertEquals(2.5f, zoom.scale)

        zoom.toggle(Offset(10f, 10f))
        assertEquals(1f to 0f, zoom.scale to zoom.offset.getDistance())
    }

    @Test
    fun aSharedFileHasTheNameOfTheOneOnTheServer() {
        val names = mapOf(
            "https://s4.anilist.co/file/anilistcdn/media/anime/cover/large/bx1-CXtrrkMpJ8Zq.png" to
                "bx1-CXtrrkMpJ8Zq.png",
            "https://example.com/a/b%20c.jpg?x=/y.gif" to "b20c.jpg",
            "https://example.com/.." to "picture",
        )
        for ((url, name) in names) assertEquals(name, fileName(url))
    }
}
