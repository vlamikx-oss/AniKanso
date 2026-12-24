// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.designsystem.component

import android.os.Looper
import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import android.view.View
import android.view.inspector.WindowInspector
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.designsystem.theme.ColorSource
import kotlinx.collections.immutable.persistentListOf
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowChoreographer
import java.time.Duration
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * A right click on Android, where `clickable` takes a press of any mouse button as a click. On the JVM, desktop's
 * `clickable` ignores the secondary button, so only this test catches a right click that also clicks the area.
 */
@RunWith(RobolectricTestRunner::class)
class SecondaryClickTest {

    /**
     * Frames wait for the clock, which [idle] moves. By default Robolectric runs the next frame at once and moves the
     * clock itself, and an open menu asks for a frame after each one, to follow its anchor: idling took many minutes.
     */
    @BeforeTest
    fun pauseFrames() = ShadowChoreographer.setPaused(true)

    @Test
    fun aRightClickDoesNotClickTheArea() {
        val clicks = mutableListOf<String>()
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        activity.setContent {
            AniKansoTheme(colorSource = ColorSource.Vermilion) {
                ClickableSurface(
                    onClick = { clicks += "the area" },
                    contextMenu = persistentListOf(ContextMenuItem("Copy") { clicks += "Copy" }),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    Text("Row")
                }
            }
        }
        idle()

        activity.window.decorView.rightClick(x = 100f, y = 100f)
        idle()

        assertEquals(emptyList(), clicks)
        // The click arrived: it opened the menu, in a window of its own.
        assertEquals(2, WindowInspector.getGlobalWindowViews().size)
    }
}

/** Runs what happens within a second, which is longer than a long press or a double click takes. */
private fun idle() = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))

/** Presses and releases the secondary button of a mouse at ([x], [y]), as Android reports a right click. */
private fun View.rightClick(x: Float, y: Float) {
    val downTime = SystemClock.uptimeMillis()
    dispatchTouchEvent(mouseEvent(downTime, MotionEvent.ACTION_DOWN, x, y, MotionEvent.BUTTON_SECONDARY))
    dispatchTouchEvent(mouseEvent(downTime, MotionEvent.ACTION_UP, x, y, buttonState = 0))
}

private fun mouseEvent(downTime: Long, action: Int, x: Float, y: Float, buttonState: Int): MotionEvent {
    val properties = MotionEvent.PointerProperties().apply {
        id = 0
        toolType = MotionEvent.TOOL_TYPE_MOUSE
    }
    val coords = MotionEvent.PointerCoords().apply {
        this.x = x
        this.y = y
    }
    return MotionEvent.obtain(
        downTime,
        SystemClock.uptimeMillis(),
        action,
        1,
        arrayOf(properties),
        arrayOf(coords),
        0,
        buttonState,
        1f,
        1f,
        0,
        0,
        InputDevice.SOURCE_MOUSE,
        0,
    )
}
