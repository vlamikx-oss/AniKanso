// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.navigation

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.SaveableStateRegistry
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import kotlinx.serialization.Serializable
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotSame
import kotlin.test.assertTrue

/** Three destinations, each with a back stack of its own, and the rules for moving between them. */
@OptIn(ExperimentalTestApi::class)
class NavigatorTest {

    @Serializable
    private data class Destination(val name: String) : NavKey

    @Serializable
    private data class Page(val name: String) : NavKey

    private val home = Destination("home")
    private val library = Destination("library")
    private val profile = Destination("profile")
    private val destinations = listOf(home, library, profile)

    private val navigator = Navigator(destinations, destinations.map { NavBackStack(it) }, mutableIntStateOf(0))

    /** What back would walk through, the current screen first. */
    private fun Navigator.wayBack(): List<NavKey> = buildList {
        add(currentScreen())
        while (canGoBack) {
            back()
            add(currentScreen())
        }
    }

    private fun Navigator.currentScreen(): NavKey = backStacks[current].last()

    @Test
    fun onlySwitchingToADestinationCountsAsPickingIt() {
        navigator.switchTo(library)
        navigator.navigate(Page("title"))
        navigator.back()
        assertEquals(1, navigator.picksOf(library))

        navigator.switchTo(library)
        navigator.switchTo(home)
        navigator.switchTo(library)
        assertEquals(3, navigator.picksOf(library))
        assertEquals(1, navigator.picksOf(home))
        assertEquals(0, navigator.picksOf(profile))
    }

    @Test
    fun closingAScreenLeavesTheOneBelowAloneWhenItIsGoneAlready() {
        navigator.navigate(Page("title"))
        navigator.navigate(Page("sheet"))

        repeat(2) { navigator.close(Page("sheet")) }

        assertEquals(Page("title"), navigator.currentScreen())
    }

    @Test
    fun startingOverClosesEveryScreenAndShowsTheFirstDestination() {
        navigator.navigate(Page("title"))
        navigator.switchTo(library)
        navigator.switchTo(profile)
        navigator.navigate(Page("settings"))
        navigator.navigate(Page("logout"))

        navigator.startOver()

        assertEquals(home, navigator.destination)
        assertEquals(destinations.map { listOf(it) }, navigator.backStacks.map { it.toList() })
        assertFalse(navigator.canGoBack)
    }

    @Test
    fun switchingKeepsEachBackStack() {
        navigator.navigate(Page("title"))
        navigator.switchTo(profile)
        navigator.navigate(Page("settings"))

        navigator.switchTo(home)
        assertEquals(Page("title"), navigator.currentScreen())

        navigator.switchTo(profile)
        assertEquals(profile, navigator.destination)
        assertEquals(Page("settings"), navigator.currentScreen())
    }

    @Test
    fun pickingTheCurrentDestinationAgainClosesEverythingAboveIt() {
        navigator.switchTo(library)
        navigator.navigate(Page("title"))
        navigator.navigate(Page("character"))

        navigator.switchTo(library)

        assertEquals(listOf<NavKey>(library, home), navigator.wayBack())
    }

    @Test
    fun backOnAnotherDestinationsOwnScreenGoesToHome() {
        navigator.switchTo(library)
        navigator.switchTo(profile)
        navigator.navigate(Page("settings"))

        assertEquals(listOf(Page("settings"), profile, home), navigator.wayBack())
    }

    @Test
    fun backOnHomesOwnScreenIsLeftToThePlatform() {
        assertFalse(navigator.canGoBack)

        navigator.back()

        assertEquals(home, navigator.currentScreen())
    }

    @Test
    fun aLinkOpensOnTheCurrentBackStackOnce() {
        navigator.switchTo(profile)

        navigator.openLink(Page("title"))
        navigator.openLink(Page("title"))

        assertEquals(listOf(Page("title"), profile, home), navigator.wayBack())
    }

    @Test
    fun aLinkToADestinationOpensItsOwnScreen() {
        navigator.switchTo(profile)
        navigator.navigate(Page("settings"))
        navigator.switchTo(library)

        navigator.openLink(profile)

        assertEquals(listOf<NavKey>(profile, home), navigator.wayBack())
    }

    @Test
    fun aScreenOfAnotherDestinationOpensThereOnce() {
        navigator.navigate(Page("title"))

        navigator.openWithin(profile, Page("settings"))
        navigator.openWithin(profile, Page("settings"))

        assertEquals(listOf(Page("settings"), profile, Page("title"), home), navigator.wayBack())
    }

    @Test
    fun openingAScreenThatIsBelowOthersClosesThem() {
        navigator.openWithin(profile, Page("settings"))
        navigator.navigate(Page("licences"))
        navigator.switchTo(library)

        navigator.openWithin(profile, Page("settings"))

        assertEquals(listOf(Page("settings"), profile, home), navigator.wayBack())
    }

    @Test
    fun aDetailTakesThePlaceOfTheDetail() {
        navigator.navigate(Page("first"))

        navigator.navigate(Page("second"), replaces = { it is Page })

        assertEquals(listOf(Page("second"), home), navigator.wayBack())
    }

    @Test
    fun aLinkThatStartsTheAppOpensAboveHome() = runComposeUiTest {
        lateinit var opened: Navigator
        setContent { opened = rememberNavigator(destinations, configuration, openedLink = Page("title")) }
        waitForIdle()

        assertEquals(listOf(Page("title"), home), opened.wayBack())
    }

    @Test
    fun theBackStacksOutliveTheProcessAndTheLinkDoesNotOpenAgain() = runComposeUiTest {
        // What the system does around the process's end: it saves the registry, and a new one starts from that.
        var registry by mutableStateOf<SaveableStateRegistry?>(SaveableStateRegistry(null) { true })
        lateinit var restored: Navigator
        setContent {
            registry?.let {
                CompositionLocalProvider(LocalSaveableStateRegistry provides it) {
                    restored = rememberNavigator(destinations, configuration, openedLink = Page("title"))
                }
            }
        }
        val first = runOnIdle { restored }
        runOnIdle {
            restored.back()
            restored.switchTo(library)
            restored.navigate(Page("character"))
            restored.switchTo(profile)
        }

        val saved = runOnIdle { registry?.performSave().also { registry = null } }
        runOnIdle { registry = SaveableStateRegistry(saved) { true } }

        runOnIdle {
            assertNotSame(first, restored)
            assertEquals(profile, restored.destination)
            assertEquals(home, restored.backStacks.first().last())
            assertTrue(restored.canGoBack)
            restored.switchTo(library)
            assertEquals(Page("character"), restored.currentScreen())
        }
    }

    /** The same page is open in two back stacks here, which mustn't share its state. */
    @Test
    fun eachBackStackKeepsTheStateOfItsScreens() = runComposeUiTest {
        lateinit var shown: Navigator
        setContent {
            shown = rememberNavigator(destinations, configuration)
            Display(shown)
        }
        runOnIdle { shown.navigate(Page("title")) }
        assertVisit(Page("title"), visit = 2)
        runOnIdle { shown.switchTo(library) }
        assertVisit(library, visit = 3)
        runOnIdle { shown.navigate(Page("title")) }
        assertVisit(Page("title"), visit = 4)

        runOnIdle { shown.switchTo(home) }
        assertVisit(Page("title"), visit = 2)

        runOnIdle { shown.switchTo(library) }
        assertVisit(Page("title"), visit = 4)

        // Closed and opened again, it starts anew.
        runOnIdle { shown.back() }
        assertVisit(library, visit = 3)
        runOnIdle { shown.navigate(Page("title")) }
        assertVisit(Page("title"), visit = 5)
    }

    private var visits = 0

    @Composable
    private fun Display(navigator: Navigator) {
        NavDisplay(
            entries = navigator.navEntries(
                entryDecorators = { listOf(rememberSaveableStateHolderNavEntryDecorator()) },
                entryProvider = remember {
                    entryProvider {
                        entry<Destination> { Visit(it) }
                        entry<Page> { Visit(it) }
                    }
                },
            ),
            onBack = navigator::back,
        )
    }

    /** Shows which screen this is, and the number it got when it was first shown, which is its saved state. */
    @Composable
    private fun Visit(key: NavKey) {
        val visit by rememberSaveable { mutableIntStateOf(++visits) }
        Column { BasicText("$key $visit", Modifier.testTag("screen")) }
    }

    private fun ComposeUiTest.assertVisit(key: NavKey, visit: Int) {
        waitForIdle()
        onNodeWithTag("screen").assertTextEquals("$key $visit")
    }

    private companion object {
        val configuration = navSavedStateConfiguration(
            setOf(
                SerializersModule {
                    polymorphic(NavKey::class) {
                        subclass(Destination::class, Destination.serializer())
                        subclass(Page::class, Page.serializer())
                    }
                },
            ),
        )
    }
}
