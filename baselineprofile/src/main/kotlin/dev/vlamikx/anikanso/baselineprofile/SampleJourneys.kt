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
import java.util.regex.Pattern

// The journeys of the baseline profile, on the Offline sample (ADR-0077). Each step waits for what it leads to, found by
// its test tag, which is a resource ID on Android. A tag here is the one in the `TestTags` of the Feature it names.

/** A cold start, until Home shows the titles of the sample's Viewer. */
internal fun MacrobenchmarkScope.startToHome() {
    killProcess()
    startApp()
    check(device.wait(Until.hasObject(By.res("home-entry")), TIMEOUT_MILLIS)) {
        "Home showed no title within $TIMEOUT_MILLIS ms. Fix: build with -Panikanso.sample.offline=true, as " +
            "docs/RELEASING.md describes, so that the app has a Viewer with a Library."
    }
}

/** Watching scrolled by three screens, two other tabs, then the manga. */
internal fun MacrobenchmarkScope.browseLibrary() {
    openLibrary()
    repeat(LIBRARY_SCREENS) {
        scroll("library-screen", Direction.DOWN)
        await("library-entry")
    }
    // By name, because the row of tabs moves as one opens.
    val otherTabs = device.findObjects(By.res("library-tab").selected(false)).take(OTHER_TABS)
        .map { it.findObject(By.desc(ANY_TEXT)).contentDescription }
    check(otherTabs.size == OTHER_TABS) { "The Library shows only the tabs $otherTabs beside the open one." }
    for (name in otherTabs) {
        val tab = By.res("library-tab").hasDescendant(By.desc(name))
        await(tab).click()
        await(By.copy(tab).selected(true))
        await("library-entry")
    }
    typeSwitch().last().click()
    awaitThat("the Library shows manga") { typeSwitch().last().isChecked }
    await("library-entry")
}

/** Media details from a row of the Library, scrolled to the last row, then back. */
internal fun MacrobenchmarkScope.readMediaDetails() {
    openLibrary()
    await("library-entry").click()
    await("media-screen")
    scrollTo("media-recommendation", within = "media-screen")
    device.pressBack()
    awaitGone("media-screen")
    await("library-entry")
}

/** The sheet that edits an entry: one more episode, another score, then closed. */
internal fun MacrobenchmarkScope.editEntry() {
    openLibrary()
    // On its title: in the middle of the row is the countdown, where a long press explains that.
    await("library-entry").findObject(By.clazz("android.widget.TextView")).longClick()
    await("library-edit-entry")
    raise("library-edit-progress")
    raise("library-edit-score")
    device.pressBack()
    awaitGone("library-edit-entry")
    await("library-entry")
}

/** Discover: a row scrolled, its Chart opened and scrolled by a screen, back, then a search typed. */
internal fun MacrobenchmarkScope.discover() {
    await("app-discover").click()
    await("discover-chart-card")
    scroll("discover-row", Direction.RIGHT)
    await("discover-chart-card")
    await("discover-see-all").click()
    await("discover-chart-title")
    scroll("discover-chart-screen", Direction.DOWN)
    await("discover-chart-title")
    device.pressBack()
    awaitGone("discover-chart-screen")
    await("discover-open-search").click()
    await("discover-search-field").text = SEARCH
    await("discover-search-result")
}

private fun MacrobenchmarkScope.openLibrary() {
    await("app-library").click()
    await("library-entry")
}

/** The two halves of the Library's switch: anime, then manga. */
private fun MacrobenchmarkScope.typeSwitch(): List<UiObject2> =
    await("library-type-switch").findObjects(By.checkable(true))

/** Clicks the last button of the field with the [tag], its +, and waits until its number is another. */
private fun MacrobenchmarkScope.raise(tag: String) {
    fun number() = await(tag).findObject(NumberField).text.orEmpty()

    val before = number()
    await(tag).findObjects(By.clickable(true)).last().click()
    awaitThat("the number of $tag changes from '$before'") { number() != before }
}

/** Scrolls what has the [tag] by most of its size. UiAutomator returns once it has stopped. */
private fun MacrobenchmarkScope.scroll(tag: String, direction: Direction) {
    val element = await(tag)
    // Away from the edges, where a swipe is the system's.
    element.setGestureMarginPercentage(EDGE)
    element.scroll(direction, SCREEN)
}

/** Scrolls [within] down until the element with the [tag] is there. What is loading meanwhile gets a moment to come. */
private fun MacrobenchmarkScope.scrollTo(tag: String, within: String) {
    repeat(MAX_SCROLLS) {
        if (device.wait(Until.hasObject(By.res(tag)), BETWEEN_SCROLLS_MILLIS)) return
        scroll(within, Direction.DOWN)
    }
    await(tag)
}

private fun MacrobenchmarkScope.await(tag: String): UiObject2 = await(By.res(tag))

private fun MacrobenchmarkScope.await(selector: BySelector): UiObject2 =
    checkNotNull(device.wait(Until.findObject(selector), TIMEOUT_MILLIS)) {
        "$selector wasn't on screen within $TIMEOUT_MILLIS ms."
    }

private fun MacrobenchmarkScope.awaitGone(tag: String) = check(device.wait(Until.gone(By.res(tag)), TIMEOUT_MILLIS)) {
    "$tag was still on screen after $TIMEOUT_MILLIS ms."
}

private fun MacrobenchmarkScope.awaitThat(what: String, isDone: () -> Boolean) {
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

private val ANY_TEXT: Pattern = Pattern.compile(".+")

private const val LIBRARY_SCREENS = 3
private const val OTHER_TABS = 2
private const val MAX_SCROLLS = 30

/** In many of the sample's titles. */
private const val SEARCH = "the"

private const val EDGE = 0.2f
private const val SCREEN = 1f
private const val TIMEOUT_MILLIS = 20_000L
private const val BETWEEN_SCROLLS_MILLIS = 500L
