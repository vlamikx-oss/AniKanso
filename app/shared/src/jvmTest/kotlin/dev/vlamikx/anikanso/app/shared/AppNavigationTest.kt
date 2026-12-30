// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.app.shared

import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.SaveableStateRegistry
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.withKeyDown
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavKey
import androidx.navigationevent.DirectNavigationEventInput
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import dev.vlamikx.anikanso.core.designsystem.theme.ColorSource
import dev.vlamikx.anikanso.core.designsystem.theme.seedColorScheme
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.SessionState
import dev.vlamikx.anikanso.core.model.shownIn
import dev.vlamikx.anikanso.core.ui.LoadFailure
import dev.vlamikx.anikanso.core.ui.syncFailedMessage
import dev.vlamikx.anikanso.feature.auth.api.LoginKey
import dev.vlamikx.anikanso.feature.discover.api.GenreSearchKey
import dev.vlamikx.anikanso.feature.discover.api.TagSearchKey
import dev.vlamikx.anikanso.feature.home.domain.sections
import dev.vlamikx.anikanso.feature.library.api.EditEntryKey
import dev.vlamikx.anikanso.feature.media.api.MediaCharactersKey
import dev.vlamikx.anikanso.feature.media.api.MediaKey
import dev.vlamikx.anikanso.feature.profile.api.StatsKey
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The whole app on the Offline sample: its destinations, and the back stack each one keeps. */
@OptIn(ExperimentalTestApi::class)
class AppNavigationTest {

    private val escape = DirectNavigationEventInput()

    @Test
    fun `the app opens on Home, and Settings stays open on Profile until back closes it`() = runSampleUiTest { graph ->
        setContent { App(graph) }
        awaitScreen(graph, "home-screen")

        onNodeWithTag("app-profile").performClick()
        awaitScreen(graph, "profile-screen")
        onNodeWithContentDescription("Settings").performClick()
        awaitScreen(graph, "settings-screen")

        onNodeWithTag("app-library").performClick()
        awaitScreen(graph, "library-screen")
        onNodeWithTag("app-profile").performClick()
        awaitScreen(graph, "settings-screen")

        goBack()
        awaitScreen(graph, "profile-screen")
        goBack()
        awaitScreen(graph, "home-screen")
    }

    @Test
    fun `Ctrl and comma opens Settings within Profile, once, from any destination`() = runSampleUiTest { graph ->
        setContent { App(graph) }
        awaitScreen(graph, "home-screen")

        openSettings()
        awaitScreen(graph, "settings-screen")
        openSettings()

        goBack()
        awaitScreen(graph, "profile-screen")
        goBack()
        awaitScreen(graph, "home-screen")
    }

    /** With the list the build wrote. The Android smoke test follows the same way, by the same tags. */
    @Test
    fun `the gear and Licences lead to the libraries of this build`() = runSampleUiTest { graph ->
        setContent { App(graph) }
        awaitScreen(graph, "home-screen")

        onNodeWithTag("app-profile").performClick()
        awaitScreen(graph, "profile-screen")
        onNodeWithTag("profile-open-settings").performClick()
        awaitScreen(graph, "settings-screen")
        onNodeWithTag("settings-open-licences").performScrollTo().performClick()
        awaitScreen(graph, "settings-licences-screen")

        await(graph) { onAllNodesWithText("AniKanso").fetchSemanticsNodes().isNotEmpty() }
        onNodeWithTag(
            "settings-licences-list",
        ).performScrollToNode(hasText("coil-compose"))

        goBack()
        awaitScreen(graph, "settings-screen")
    }

    /** The desktop has no wallpaper colours, so its default is vermilion. */
    @Test
    fun `a pick in Settings re-themes the whole app at once`() = runSampleUiTest { graph ->
        setContent { App(graph) }
        awaitScreen(graph, "home-screen")
        openSettings()
        awaitScreen(graph, "settings-screen")

        // The first theme, System default, is dark on a computer whose own theme is.
        onNodeWithText("Light").performScrollTo().performClick()
        awaitBackground(graph, schemeOf(ColorSource.Vermilion, dark = false).surface)

        onNodeWithContentDescription("Teal").performScrollTo().performClick()
        awaitBackground(graph, schemeOf(ColorSource.Teal, dark = false).surface)

        onNodeWithText("Dark").performScrollTo().performClick()
        awaitBackground(graph, schemeOf(ColorSource.Teal, dark = true).surface)

        onNodeWithText("Pure black").performScrollTo().performClick()
        awaitBackground(graph, Color.Black)
    }

    @Test
    fun `Log out asks first, then leaves a Guest on Home and closes every other screen`() = runSampleUiTest { graph ->
        // Settings has an account once the Viewer is in the database.
        runBlocking { graph.syncRunner.syncNow() }
        setContent { App(graph) }
        awaitScreen(graph, "home-screen")
        onNodeWithTag("app-discover").performClick()
        awaitScreen(graph, "discover-screen")
        onNodeWithTag("discover-open-search").performClick()
        awaitScreen(graph, "discover-search-screen")
        openSettings()
        awaitScreen(graph, "settings-screen")
        awaitText(graph, "Log out")

        onNodeWithText("Log out").performScrollTo().performClick()
        awaitText(graph, "Log out?")
        onNodeWithText("Cancel").performClick()
        await(graph) { onAllNodesWithText("Log out?").fetchSemanticsNodes().isEmpty() }
        assertIs<SessionState.LoggedIn>(graph.session.state.value)

        onNodeWithText("Log out").performScrollTo().performClick()
        awaitText(graph, "Log out?")
        // The row behind the dialog says the same.
        onAllNodesWithText("Log out").onLast().performClick()

        awaitScreen(graph, "home-screen")
        onNodeWithTag("home-guest-card").assertExists()
        onNodeWithTag("app-discover").performClick()
        awaitScreen(graph, "discover-screen")
        onNodeWithTag("app-profile").performClick()
        awaitScreen(graph, "profile-screen")
    }

    @Test
    fun `a logout that ended after the app was left closes the screens it is restored with`() =
        runSampleUiTest { graph ->
            // What the system does around the process's end: it saves the registry, and a new one starts from that.
            var registry by mutableStateOf<SaveableStateRegistry?>(SaveableStateRegistry(null) { true })
            setContent {
                registry?.let { CompositionLocalProvider(LocalSaveableStateRegistry provides it) { App(graph) } }
            }
            awaitScreen(graph, "home-screen")
            openSettings()
            awaitScreen(graph, "settings-screen")

            val saved = runOnIdle { registry?.performSave().also { registry = null } }
            waitForIdle()
            runBlocking { graph.loginRepository.logOut() }
            runOnIdle { registry = SaveableStateRegistry(saved) { true } }

            awaitScreen(graph, "home-screen")
            onNodeWithTag("app-profile").performClick()
            awaitScreen(graph, "profile-screen")
        }

    @Test
    fun `a login in the Offline sample returns at once to where it was opened`() = runSampleUiTest { graph ->
        val links = Channel<NavKey>(Channel.BUFFERED)
        setContent { App(graph, newLinks = links.receiveAsFlow()) }
        awaitScreen(graph, "home-screen")
        runBlocking { graph.loginRepository.logOut() }
        await(graph) {
            onAllNodesWithTag("home-guest-card").fetchSemanticsNodes().isNotEmpty()
        }

        onNodeWithTag("app-library").performClick()
        awaitScreen(graph, "library-screen")

        // Frame by frame, to see the login before it closes.
        mainClock.autoAdvance = false
        links.trySend(LoginKey)
        val opened = (1..MAX_FRAMES).any {
            mainClock.advanceTimeByFrame()
            onAllNodesWithTag("login-screen").fetchSemanticsNodes().isNotEmpty()
        }
        assertTrue(opened)
        mainClock.autoAdvance = true

        awaitScreen(graph, "library-screen")
        assertIs<SessionState.LoggedIn>(graph.session.state.value)
    }

    @Test
    fun `the field on Discover opens the search, which finds titles and people as someone types`() =
        runSampleUiTest { graph ->
            setContent { App(graph) }
            awaitScreen(graph, "home-screen")
            onNodeWithTag("app-discover").performClick()
            awaitScreen(graph, "discover-screen")

            onNodeWithTag("discover-open-search").performClick()
            awaitScreen(graph, "discover-search-screen")
            onNodeWithTag("discover-search-field").assertIsFocused().performTextInput("last tick")
            // Not by its title: the language of that depends on whether the Viewer has been loaded yet.
            await(graph) {
                onAllNodesWithTag("discover-search-result").fetchSemanticsNodes().size == 1
            }
            onNodeWithTag("discover-search-field").performTextReplacement("paper")
            onNodeWithText("Studios").performClick()
            await(graph) {
                onAllNodesWithText("Studio Paperlantern").fetchSemanticsNodes().isNotEmpty()
            }

            goBack()
            awaitScreen(graph, "discover-screen")
        }

    @Test
    fun `Ctrl and F searches the Library, and going back leaves the search before the screen`() =
        runSampleUiTest { graph ->
            val escape = DirectNavigationEventInput()
            setContent {
                val dispatcher = LocalNavigationEventDispatcherOwner.current?.navigationEventDispatcher
                DisposableEffect(dispatcher) {
                    dispatcher?.addInput(escape)
                    onDispose { dispatcher?.removeInput(escape) }
                }
                App(graph)
            }
            awaitScreen(graph, "home-screen")
            onNodeWithTag("app-library").performClick()
            awaitScreen(graph, "library-screen")
            // Nothing else fetches the Library here.
            onRoot().performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.R) } }

            onRoot().performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.F) } }
            onNodeWithTag("library-search-field").assertIsFocused().performTextInput("zzz")
            await(graph) {
                onAllNodesWithText("No anime matches ‘zzz’").fetchSemanticsNodes().isNotEmpty()
            }

            // As the desktop's window does on Escape, and Android on back.
            runOnIdle { escape.backCompleted() }
            await(graph) {
                onAllNodesWithTag("library-search-field").fetchSemanticsNodes().isEmpty()
            }
            awaitScreen(graph, "library-screen")
            runOnIdle { escape.backCompleted() }
            awaitScreen(graph, "home-screen")
        }

    @Test
    fun `See all on a Season opens it, and back leaves it however many Seasons were stepped through`() =
        runSampleUiTest { graph ->
            setContent { App(graph) }
            awaitScreen(graph, "home-screen")
            onNodeWithTag("app-discover").performClick()
            awaitScreen(graph, "discover-screen")

            // The second row is this season's.
            onAllNodesWithText("See all")[1].performClick()
            awaitScreen(graph, "discover-seasonal-screen")
            awaitTitles(graph)
            repeat(2) { onNodeWithContentDescription("Next season").performClick() }
            await(graph) {
                onAllNodesWithText("No anime for", substring = true).fetchSemanticsNodes().isNotEmpty()
            }
            onNodeWithContentDescription("Previous season").performClick()
            awaitTitles(graph)

            goBack()
            awaitScreen(graph, "discover-screen")
        }

    @Test
    fun `a poster on Discover opens its details, and back returns to the row`() = runSampleUiTest { graph ->
        setContent { App(graph) }
        awaitScreen(graph, "home-screen")
        onNodeWithTag("app-discover").performClick()
        awaitScreen(graph, "discover-screen")
        await(graph) {
            onAllNodesWithTag("discover-chart-card").fetchSemanticsNodes().isNotEmpty()
        }

        onAllNodesWithTag("discover-chart-card").onFirst().performClick()
        awaitScreen(graph, "media-screen")
        await(graph) {
            onAllNodesWithContentDescription("Popularity", substring = true).fetchSemanticsNodes().isNotEmpty()
        }

        goBack()
        awaitScreen(graph, "discover-screen")
    }

    @Test
    fun `a page shows who speaks its characters in the language of the Settings, and its relations open`() =
        runSampleUiTest { graph ->
            setContent { App(graph) }
            awaitScreen(graph, "home-screen")
            onNodeWithTag("app-discover").performClick()
            awaitScreen(graph, "discover-screen")
            await(graph) {
                onAllNodesWithTag("discover-chart-card").fetchSemanticsNodes().isNotEmpty()
            }
            onAllNodesWithTag("discover-chart-card").onFirst().performClick()
            awaitScreen(graph, "media-screen")
            awaitText(graph, "Characters")
            await(graph) { voices().isNotEmpty() }
            val japanese = voices()

            openSettings()
            awaitScreen(graph, "settings-screen")
            onNodeWithText("Voice actor language").performScrollTo().performClick()
            onNodeWithText("English").performClick()
            // The page is still open there.
            onNodeWithTag("app-discover").performClick()
            awaitScreen(graph, "media-screen")
            await(graph) { voices().let { it.isNotEmpty() && it != japanese } }
            val source = onNodeWithContentDescription("Source, ", substring = true)
            source.requestFocus()
            waitForIdle()
            source.performClick()
            // The source of an anime is a manga, whose characters nobody speaks.
            await(graph) {
                onAllNodesWithTag("media-character").fetchSemanticsNodes().isNotEmpty() && voices().isEmpty()
            }
            onNodeWithContentDescription("Adaptation, ", substring = true).assertExists()
        }

    @Test
    fun `See all opens a list of the title, whose posters open, and back returns to the page`() =
        runSampleUiTest { graph ->
            val links = Channel<NavKey>(Channel.BUFFERED)
            setContent { App(graph, newLinks = links.receiveAsFlow()) }
            awaitScreen(graph, "home-screen")
            links.trySend(MediaKey(SampleAnime.first))
            awaitScreen(graph, "media-screen")
            // The lists are fetched as they come near.
            await(graph) {
                onAllNodesWithContentDescription("Official Site · Japanese").fetchSemanticsNodes().isNotEmpty()
            }
            onNodeWithContentDescription("Official Site · Japanese").performScrollTo()

            for (list in listOf("Characters", "Staff", "Relations", "Recommendations")) {
                await(graph) {
                    onAllNodesWithContentDescription("See all: $list").fetchSemanticsNodes().isNotEmpty()
                }
                onNodeWithContentDescription("See all: $list").performScrollTo().performClick()
                awaitScreen(graph, "media-list-screen")
                await(graph) {
                    onAllNodesWithTag("media-list-item").fetchSemanticsNodes().isNotEmpty()
                }
                if (list != "Recommendations") {
                    goBack()
                    awaitScreen(graph, "media-screen")
                }
            }

            onAllNodesWithTag("media-list-item").onFirst().performClick()
            awaitScreen(graph, "media-screen")
            goBack()
            awaitScreen(graph, "media-list-screen")
        }

    @Test
    fun `a character opens from a page and from its list, and their titles open`() = runSampleUiTest { graph ->
        val links = Channel<NavKey>(Channel.BUFFERED)
        setContent { App(graph, newLinks = links.receiveAsFlow()) }
        awaitScreen(graph, "home-screen")
        links.trySend(MediaKey(SampleAnime.first))
        awaitScreen(graph, "media-screen")
        // The characters are fetched as they come near.
        await(graph) {
            onAllNodesWithContentDescription("Official Site · Japanese").fetchSemanticsNodes().isNotEmpty()
        }
        onNodeWithContentDescription("Official Site · Japanese").performScrollTo()
        awaitTag(graph, "media-character")
        val character = onAllNodes(hasClickAction() and hasAnyAncestor(hasTestTag("media-character"))).onFirst()
        character.requestFocus()
        waitForIdle()
        character.performClick()

        awaitScreen(graph, "credits-character-screen")
        awaitTag(graph, "credits-info")
        onNodeWithTag("credits-media-tab").performClick()
        awaitTag(graph, "credits-media-item")
        openFirst("credits-media-item")
        awaitScreen(graph, "media-screen")
        goBack()
        // The tab is still open.
        awaitScreen(graph, "credits-character-screen")
        awaitTag(graph, "credits-media-item")
        goBack()

        awaitScreen(graph, "media-screen")
        onNodeWithContentDescription("See all: Characters").performScrollTo().performClick()
        awaitTag(graph, "media-list-item")
        openFirst("media-list-item")
        awaitScreen(graph, "credits-character-screen")
    }

    /** Any other link opens in the browser. */
    @Test
    fun `an anilist_co link in a description opens in the app, on a title's page and on a character's`() =
        runSampleUiTest { graph ->
            val links = Channel<NavKey>(Channel.BUFFERED)
            val browser = RecordingUriHandler()
            setContent {
                CompositionLocalProvider(LocalUriHandler provides browser) {
                    App(graph, newLinks = links.receiveAsFlow())
                }
            }
            awaitScreen(graph, "home-screen")
            links.trySend(MediaKey(SampleAnime.first + 1))
            awaitScreen(graph, "media-screen")
            openLink(graph, to = "https://anilist.co/character/")

            awaitScreen(graph, "credits-character-screen")
            openLink(graph, to = "https://anilist.co/anime/")
            awaitScreen(graph, "media-screen")
            goBack()

            awaitScreen(graph, "credits-character-screen")
            openLink(graph, to = "https://example.com/")
            await(graph) { browser.opened.isNotEmpty() }
            assertTrue(browser.opened.single().startsWith("https://example.com/"))
        }

    @Test
    fun `a voice actor opens from a character, and their characters and titles open`() = runSampleUiTest { graph ->
        val links = Channel<NavKey>(Channel.BUFFERED)
        setContent { App(graph, newLinks = links.receiveAsFlow()) }
        awaitScreen(graph, "home-screen")
        links.trySend(MediaCharactersKey(SampleAnime.first))
        awaitTag(graph, "media-list-item")
        openFirst("media-list-item")
        awaitScreen(graph, "credits-character-screen")
        onNodeWithTag("credits-media-tab").performClick()
        awaitTag(graph, "credits-media-item")

        onAllNodesWithContentDescription("Voiced by", substring = true).onFirst().performClick()
        awaitScreen(graph, "credits-staff-screen")
        awaitTag(graph, "credits-characters-tab")
        onNodeWithTag("credits-characters-tab").performClick()
        awaitTag(graph, "credits-character-item")
        openFirst("credits-character-item")
        awaitScreen(graph, "credits-character-screen")
        goBack()

        awaitScreen(graph, "credits-staff-screen")
        onNodeWithTag("credits-media-tab").performClick()
        awaitTag(graph, "credits-media-item")
        openFirst("credits-media-item")
        awaitScreen(graph, "media-screen")
    }

    @Test
    fun `a card on Profile opens the Stats of its type, and back returns to it`() = runSampleUiTest { graph ->
        runBlocking { graph.syncRunner.syncNow() }
        setContent { App(graph) }
        awaitScreen(graph, "home-screen")
        onNodeWithTag("app-profile").performClick()
        awaitScreen(graph, "profile-screen")

        for ((card, title) in listOf("Anime" to "Anime stats", "Manga" to "Manga stats")) {
            awaitText(graph, card)
            onNodeWithText(card).performClick()
            awaitScreen(graph, "profile-stats-screen")
            onNodeWithText(title).assertIsDisplayed()
            await(graph) {
                onAllNodesWithContentDescription("Score: ", substring = true).fetchSemanticsNodes().isNotEmpty()
            }
            goBack()
            awaitScreen(graph, "profile-screen")
        }
    }

    @Test
    fun `a row of each list of the Stats opens its search or its page, and back returns to the list`() =
        runSampleUiTest { graph ->
            runBlocking { graph.syncRunner.syncNow() }
            val links = Channel<NavKey>(Channel.BUFFERED)
            setContent { App(graph, newLinks = links.receiveAsFlow()) }
            awaitScreen(graph, "home-screen")
            links.trySend(StatsKey(MediaType.ANIME))
            awaitScreen(graph, "profile-stats-screen")

            val opened = listOf(
                "Genres" to "discover-search-screen",
                "Tags" to "discover-search-screen",
                "Staff" to "credits-staff-screen",
                "Voice actors" to "credits-staff-screen",
                "Studios" to "credits-studio-screen",
            )
            for ((tab, screen) in opened) {
                onNodeWithText(tab).performScrollTo().performClick()
                // The rows of the tab before it are gone then.
                waitForIdle()
                awaitTag(graph, "profile-stats-item")
                openFirst("profile-stats-item")
                awaitScreen(graph, screen)
                goBack()
                awaitScreen(graph, "profile-stats-screen")
                onNodeWithText(tab).assertIsSelected()
            }
        }

    @Test
    fun `a studio opens from the facts of a title, and its titles open`() = runSampleUiTest { graph ->
        val name = runBlocking { graph.studiosOfTheFirstTitle().first().name }
        val links = Channel<NavKey>(Channel.BUFFERED)
        setContent { App(graph, newLinks = links.receiveAsFlow()) }
        awaitScreen(graph, "home-screen")
        links.trySend(MediaKey(SampleAnime.first))
        awaitScreen(graph, "media-screen")
        awaitText(graph, name)

        onNodeWithText(name).performScrollTo().performClick()
        awaitScreen(graph, "credits-studio-screen")
        awaitTag(graph, "credits-media-item")
        openFirst("credits-media-item")
        awaitScreen(graph, "media-screen")
        goBack()
        awaitScreen(graph, "credits-studio-screen")
    }

    @Test
    fun `a title on Home opens its details, and its edit sheet with a long press`() = runSampleUiTest { graph ->
        runBlocking { graph.syncRunner.syncNow() }
        val library = runBlocking { graph.homeRepository.library().first() }!!
        val first = library.sections().values.first().first()
        val title = first.media.title.shownIn(library.titleLanguage)
        setContent { App(graph) }
        awaitScreen(graph, "home-screen")
        awaitText(graph, title)

        onNodeWithText(title).performClick()
        awaitScreen(graph, "media-screen")
        goBack()
        awaitScreen(graph, "home-screen")

        onNodeWithText(title).performTouchInput { longClick() }
        awaitSheet(graph, open = true)
        onNodeWithTag("home-screen").assertExists()
    }

    @Test
    fun `a message stays over every destination, and its button closes it`() = runSampleUiTest { graph ->
        setContent { App(graph) }
        awaitScreen(graph, "home-screen")
        var retries = 0

        graph.appMessages.post(syncFailedMessage(LoadFailure.Offline) { retries++ })
        await(graph) { onAllNodesWithText(SYNC_FAILED).fetchSemanticsNodes().size == 1 }
        // It would time out while the screens change.
        mainClock.autoAdvance = false
        onNodeWithTag("app-library").performClick()
        mainClock.advanceTimeBy(1_000)
        onNodeWithTag("library-screen").assertExists()
        onNodeWithText(SYNC_FAILED).assertIsDisplayed()
        onNodeWithText("Retry").performClick()
        mainClock.autoAdvance = true

        await(graph) { onAllNodesWithText(SYNC_FAILED).fetchSemanticsNodes().isEmpty() }
        assertEquals(1, retries)
    }

    @Test
    fun `a link to a genre opens the search with it, and one to a tag with that`() = runSampleUiTest { graph ->
        val links = Channel<NavKey>(Channel.BUFFERED)
        setContent { App(graph, newLinks = links.receiveAsFlow()) }
        awaitScreen(graph, "home-screen")

        links.trySend(GenreSearchKey(MediaType.MANGA, "Slice of Life"))
        awaitScreen(graph, "discover-search-screen")
        onNodeWithTag("discover-search-field").assertIsNotFocused()
        onNodeWithContentDescription("Genres & tags: Slice of Life").assertExists()
        await(graph) {
            onAllNodesWithTag("discover-search-result").fetchSemanticsNodes().isNotEmpty()
        }

        links.trySend(TagSearchKey(MediaType.ANIME, "Food"))
        await(graph) {
            onAllNodesWithContentDescription("Genres & tags: Food").fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun `an entry is edited in a sheet over the Library, and removed with a way back`() = runSampleUiTest { graph ->
        runBlocking { graph.syncRunner.syncNow() }
        val row = runBlocking { graph.libraryRepository.page(MediaType.ANIME, tab = null).first() }!!.rows.first()
        val links = Channel<NavKey>(Channel.BUFFERED)
        setContent { AppWithEscape(graph, links) }
        awaitScreen(graph, "home-screen")
        onNodeWithTag("app-library").performClick()
        awaitScreen(graph, "library-screen")
        fun status() = runBlocking { graph.database.libraryEditWriteDao().entry(row.media.id)?.entry?.status }

        links.trySend(EditEntryKey(row.media.id))
        awaitSheet(graph, open = true)
        onNodeWithTag("library-screen").assertExists()
        onNodeWithContentDescription("Paused").performClick()
        await(graph) { status() == MediaListStatus.PAUSED }

        pressEscape()
        awaitSheet(graph, open = false)
        awaitScreen(graph, "library-screen")

        links.trySend(EditEntryKey(row.media.id))
        awaitSheet(graph, open = true)
        onNodeWithText("Remove").performClick()
        awaitSheet(graph, open = false)
        await(graph) { onAllNodesWithText("Undo").fetchSemanticsNodes().isNotEmpty() }
        assertNull(status())
        onNodeWithText("Undo").performClick()
        await(graph) { status() == MediaListStatus.PAUSED }
    }

    /** The app draws each screen in the window's new size while the sheet is open, and back still works after it. */
    @Test
    fun `after a resize under the sheet the app is there once it closes`() = runSampleUiTest { graph ->
        runBlocking { graph.syncRunner.syncNow() }
        val row = runBlocking { graph.libraryRepository.page(MediaType.ANIME, tab = null).first() }!!.rows.first()
        val links = Channel<NavKey>(Channel.BUFFERED)
        var size by mutableStateOf(DpSize(1000.dp, 700.dp))
        setContent { AppWithEscape(graph, links, Modifier.requiredSize(size)) }
        awaitScreen(graph, "home-screen")
        onNodeWithTag("app-library").performClick()
        awaitScreen(graph, "library-screen")

        for (next in listOf(DpSize(400.dp, 700.dp), DpSize(1000.dp, 700.dp))) {
            links.trySend(EditEntryKey(row.media.id))
            awaitSheet(graph, open = true)
            size = next
            waitForIdle()
            pressEscape()
            awaitSheet(graph, open = false)
            awaitScreen(graph, "library-screen")
            onNodeWithTag("library-screen").assertIsDisplayed()
        }
        goBack()
        awaitScreen(graph, "home-screen")
    }

    /** The app, with [escape] as its window's Escape key, which the desktop turns into back. */
    @Composable
    private fun AppWithEscape(graph: SampleGraph, links: Channel<NavKey>, modifier: Modifier = Modifier) {
        val dispatcher = LocalNavigationEventDispatcherOwner.current?.navigationEventDispatcher
        DisposableEffect(dispatcher) {
            dispatcher?.addInput(escape)
            onDispose { dispatcher?.removeInput(escape) }
        }
        App(graph, modifier, newLinks = links.receiveAsFlow())
    }

    private fun ComposeUiTest.pressEscape() = runOnIdle { escape.backCompleted() }

    private fun ComposeUiTest.awaitSheet(graph: SampleGraph, open: Boolean) = await(graph) {
        onAllNodesWithTag("library-edit-entry").fetchSemanticsNodes().isNotEmpty() == open
    }

    private fun schemeOf(source: ColorSource, dark: Boolean) = seedColorScheme(checkNotNull(source.seed), dark)

    /** Waits until the settings page's bottom end corner, where nothing is drawn, has [color]. */
    private fun ComposeUiTest.awaitBackground(graph: SampleGraph, color: Color) = await(graph) {
        val image = onNodeWithTag("settings-screen").captureToImage()
        image.toPixelMap()[image.width - 1, image.height - 1].toArgb() == color.toArgb()
    }

    private fun ComposeUiTest.awaitTitles(graph: SampleGraph) = await(graph) {
        onAllNodesWithTag("discover-chart-title").fetchSemanticsNodes().isNotEmpty()
    }

    private fun ComposeUiTest.awaitTag(graph: SampleGraph, tag: String) = await(graph) {
        onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
    }

    private fun ComposeUiTest.awaitText(graph: SampleGraph, text: String) = await(graph) {
        onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
    }

    /** Clicks the first link whose address starts with [to], with the mouse. */
    private fun ComposeUiTest.openLink(graph: SampleGraph, to: String) {
        fun AnnotatedString.link() = getLinkAnnotations(0, length).find { link ->
            (link.item as? LinkAnnotation.Url)?.url.orEmpty().startsWith(to)
        }

        val text = SemanticsMatcher("has a link to $to") { node ->
            node.config.getOrNull(SemanticsProperties.Text).orEmpty().any { it.link() != null }
        }
        await(graph) { onAllNodes(text).fetchSemanticsNodes().isNotEmpty() }
        val node = onNode(text).performScrollTo()
        val layouts = mutableListOf<TextLayoutResult>()
        node.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { check(it(layouts)) }
        val layout = layouts.single()
        val link = checkNotNull(layout.layoutInput.text.link())
        node.performMouseInput { click(layout.getBoundingBox(link.start).center) }
    }

    /** Clicks the first item with [tag], and not the voice actor it may have. */
    private fun ComposeUiTest.openFirst(tag: String) =
        onAllNodes(hasClickAction() and (hasTestTag(tag) or hasAnyAncestor(hasTestTag(tag)))).onFirst().performClick()

    /** The voice actors of the characters on a page. */
    private fun ComposeUiTest.voices(): List<String> =
        onAllNodesWithContentDescription("Voiced by", substring = true).fetchSemanticsNodes()
            .flatMap { it.config[SemanticsProperties.ContentDescription] }

    private fun ComposeUiTest.openSettings() = onAllNodes(isRoot()).onFirst().performKeyInput {
        withKeyDown(Key.CtrlLeft) { pressKey(Key.Comma) }
    }

    /** The tooltip of a button that was just clicked is a root of its own, after the screen's. */
    private fun ComposeUiTest.goBack() = onAllNodes(isRoot()).onFirst().performKeyInput {
        withKeyDown(Key.AltLeft) { pressKey(Key.DirectionLeft) }
    }

    /** Waits until [tag] is the only screen: the one before it is gone once the change has been animated. */
    private fun ComposeUiTest.awaitScreen(graph: SampleGraph, tag: String) = await(graph) {
        val shown = ScreenTags.filter { onAllNodesWithTag(it).fetchSemanticsNodes().isNotEmpty() }
        shown == listOf(tag)
    }
}

private class RecordingUriHandler : UriHandler {
    val opened = mutableListOf<String>()

    override fun openUri(uri: String) {
        opened += uri
    }
}

/** More than it takes to open a screen. */
private const val MAX_FRAMES = 60

private const val SYNC_FAILED = "Couldn’t sync. You’re offline"

private val ScreenTags = listOf(
    "home-screen",
    "library-screen",
    "media-screen",
    "media-list-screen",
    "credits-character-screen",
    "credits-staff-screen",
    "credits-studio-screen",
    "discover-screen",
    "discover-search-screen",
    "discover-seasonal-screen",
    "profile-screen",
    "profile-stats-screen",
    "settings-screen",
    "settings-licences-screen",
    "login-screen",
)
