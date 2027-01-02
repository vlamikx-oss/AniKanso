// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.baselineprofile

import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.Condition
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.StaleObjectException
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until

// What the journeys are made of. Nothing here sleeps for a fixed time: each waits for something to be so.

/** Clicks the last button of the field with the [tag], its +, and waits until its number is another. */
internal fun MacrobenchmarkScope.raise(tag: String) {
    fun number() = await(tag).findObject(NumberField).text.orEmpty()

    val before = number()
    await(tag).findObjects(By.clickable(true)).last().click()
    awaitThat("the number of $tag changes from '$before'") { number() != before }
}

/** Scrolls what has the [tag] by most of its size. UiAutomator returns once it has stopped. */
internal fun MacrobenchmarkScope.scroll(tag: String, direction: Direction) {
    val element = await(tag)
    // Away from the edges, where a swipe is the system's.
    element.setGestureMarginPercentage(EDGE)
    element.scroll(direction, SCREEN)
}

/** Scrolls [within] down until the element with the [tag] is there. What is loading meanwhile gets a moment to come. */
internal fun MacrobenchmarkScope.scrollTo(tag: String, within: String) {
    repeat(MAX_SCROLLS) {
        if (device.wait(Until.hasObject(By.res(tag)), BETWEEN_SCROLLS_MILLIS)) return
        scroll(within, Direction.DOWN)
    }
    await(tag)
}

internal fun MacrobenchmarkScope.await(tag: String): UiObject2 = await(By.res(tag))

internal fun MacrobenchmarkScope.await(selector: BySelector): UiObject2 =
    checkNotNull(device.wait(Until.findObject(selector), TIMEOUT_MILLIS)) {
        "$selector wasn't on screen within $TIMEOUT_MILLIS ms."
    }

internal fun MacrobenchmarkScope.awaitGone(tag: String) = check(device.wait(Until.gone(By.res(tag)), TIMEOUT_MILLIS)) {
    "$tag was still on screen after $TIMEOUT_MILLIS ms."
}

internal fun MacrobenchmarkScope.awaitThat(what: String, isDone: () -> Boolean) {
    val done = Condition<UiDevice, Boolean> {
        try {
            isDone()
        } catch (_: StaleObjectException) {
            // It was drawn anew while it was read.
            false
        }
    }
    check(device.wait(done, TIMEOUT_MILLIS)) { "Waited $TIMEOUT_MILLIS ms until $what." }
}

private val NumberField: BySelector = By.clazz("android.widget.EditText")

private const val MAX_SCROLLS = 30
private const val EDGE = 0.2f
private const val SCREEN = 1f
internal const val TIMEOUT_MILLIS = 20_000L
private const val BETWEEN_SCROLLS_MILLIS = 500L
