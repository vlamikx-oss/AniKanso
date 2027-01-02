// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.app.shared

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.material3.Icon
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.scene.DialogSceneStrategy
import androidx.navigation3.ui.LocalNavAnimatedContentScope
import androidx.navigation3.ui.NavDisplay
import coil3.compose.setSingletonImageLoaderFactory
import dev.vlamikx.anikanso.app.shared.generated.resources.Res
import dev.vlamikx.anikanso.app.shared.generated.resources.destination_discover
import dev.vlamikx.anikanso.app.shared.generated.resources.destination_home
import dev.vlamikx.anikanso.app.shared.generated.resources.destination_library
import dev.vlamikx.anikanso.app.shared.generated.resources.destination_profile
import dev.vlamikx.anikanso.core.designsystem.component.AdaptiveNavigationScaffold
import dev.vlamikx.anikanso.core.designsystem.component.LocalBlurAdultCovers
import dev.vlamikx.anikanso.core.designsystem.component.NavigationLabel
import dev.vlamikx.anikanso.core.designsystem.component.Tooltip
import dev.vlamikx.anikanso.core.designsystem.icon.AppIcons
import dev.vlamikx.anikanso.core.designsystem.motion.CoverFlightLayout
import dev.vlamikx.anikanso.core.designsystem.motion.CoverFlightScreen
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.designsystem.theme.ColorSource
import dev.vlamikx.anikanso.core.designsystem.theme.ThemeMode
import dev.vlamikx.anikanso.core.model.SessionState
import dev.vlamikx.anikanso.core.navigation.BottomSheetSceneStrategy
import dev.vlamikx.anikanso.core.navigation.DeepLinkCodec
import dev.vlamikx.anikanso.core.navigation.Navigator
import dev.vlamikx.anikanso.core.navigation.SheetFrame
import dev.vlamikx.anikanso.core.navigation.navEntries
import dev.vlamikx.anikanso.core.navigation.navSavedStateConfiguration
import dev.vlamikx.anikanso.core.navigation.rememberListDetailSceneStrategy
import dev.vlamikx.anikanso.core.navigation.rememberNavigator
import dev.vlamikx.anikanso.core.ui.AppShortcuts
import dev.vlamikx.anikanso.core.ui.KeyboardShortcut
import dev.vlamikx.anikanso.core.ui.KeyboardShortcutRoot
import dev.vlamikx.anikanso.core.ui.KeyboardShortcutState
import dev.vlamikx.anikanso.core.ui.LocalAniListCountdown
import dev.vlamikx.anikanso.core.ui.LocalOnline
import dev.vlamikx.anikanso.core.ui.countdown
import dev.vlamikx.anikanso.core.ui.description.LocalInAppLinks
import dev.vlamikx.anikanso.core.ui.withShortcut
import dev.vlamikx.anikanso.feature.auth.api.Session
import dev.vlamikx.anikanso.feature.discover.api.DiscoverKey
import dev.vlamikx.anikanso.feature.home.api.HomeKey
import dev.vlamikx.anikanso.feature.library.api.LibraryKey
import dev.vlamikx.anikanso.feature.profile.api.ProfileKey
import dev.vlamikx.anikanso.feature.settings.api.DeviceSettings
import dev.vlamikx.anikanso.feature.settings.api.SettingsKey
import dev.vlamikx.anikanso.feature.settings.domain.SettingsRepository
import dev.vlamikx.anikanso.feature.settings.domain.ThemeSetting
import dev.vlamikx.anikanso.feature.settings.presentation.toColorSource
import dev.zacsweers.metrox.viewmodel.LocalMetroViewModelFactory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flow
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * The whole app, shared by Android and desktop.
 *
 * [openedLink] is the screen a deep link opened the app on, and [newLinks] are the ones that arrive while it runs.
 * Nothing outside the desktop app links into it (ADR-0048). [shortcuts] tells what each keyboard shortcut runs, for the
 * desktop menu bar.
 * [onStart] runs whenever there is something to draw, the first time when the app stops being empty.
 * [sheetFrame] draws the sheets. Each is a window of its own, which [modifier] doesn't reach.
 */
@Composable
fun App(
    graph: AppGraphBase,
    modifier: Modifier = Modifier,
    openedLink: NavKey? = null,
    newLinks: Flow<NavKey> = emptyFlow(),
    shortcuts: KeyboardShortcutState = remember { KeyboardShortcutState() },
    onStart: () -> Unit = {},
    sheetFrame: SheetFrame = remember { AppSheet() },
) {
    setSingletonImageLoaderFactory(graph.imageLoaderFactory::newImageLoader)

    val look = lookOnceStarted(graph) ?: return
    SideEffect { onStart() }

    AniKansoTheme(look.themeMode, look.colorSource, look.pureBlack) {
        val navigator = rememberAppNavigator(graph, openedLink, newLinks)
        ProvideToScreens(graph, navigator) {
            val entryProvider = remember(graph, navigator) {
                entryProvider<NavKey> {
                    graph.entryInstallers.forEach { installer -> with(installer) { install(navigator) } }
                }
            }

            // Ctrl+1, Ctrl+2 and so on open the destinations, as their items in the bar or rail do, and Ctrl+, opens the
            // settings, as Profile's gear does. The screens add their own shortcuts. Back is here too: a destination's
            // first screen has no back button to add it.
            val openingShortcuts = remember(navigator) {
                TopLevelDestinations.mapNotNull { destination ->
                    destination.shortcut?.let { it to { navigator.switchTo(destination.key) } }
                }.toMap() + (AppShortcuts.Settings to { navigator.openWithin(ProfileKey, SettingsKey) })
            }
            val back = if (navigator.canGoBack) mapOf(AppShortcuts.Back to navigator::back) else emptyMap()
            KeyboardShortcutRoot(openingShortcuts + back, modifier, state = shortcuts) {
                // A bar on a narrow window, a rail on a wide one.
                AdaptiveNavigationScaffold(
                    navigationItems = {
                        TopLevelDestinations.forEach { destination ->
                            val selected = navigator.destination == destination.key
                            item(
                                selected = selected,
                                onClick = { navigator.switchTo(destination.key) },
                                icon = { DestinationIcon(destination, selected) },
                                label = { NavigationLabel(stringResource(destination.label)) },
                                modifier = Modifier.pointerHoverIcon(PointerIcon.Hand).testTag(destination.testTag),
                            )
                        }
                    },
                ) {
                    // The rail takes part of a wide window, so the panes count only the width left beside it.
                    BoxWithConstraints {
                        CoverFlightLayout {
                            NavDisplay(
                                entries = navigator.navEntries(
                                    entryDecorators = { entryDecorators() },
                                    entryProvider = entryProvider,
                                ),
                                onBack = navigator::back,
                                transitionSpec = { ScreenFade },
                                popTransitionSpec = { ScreenFade },
                                sceneStrategies = listOf(
                                    // First, because a dialog lies over what the next one shows.
                                    remember { DialogSceneStrategy() },
                                    // A sheet goes over whatever the other strategies make of the rest.
                                    BottomSheetSceneStrategy(sheetFrame),
                                    // Shows a list entry and a detail entry side by side when there is room for both,
                                    // else one at a time. Their metadata says which is which.
                                    rememberListDetailSceneStrategy(
                                        paneSeparator = PaneSeparator,
                                        availableWidth = maxWidth,
                                    ),
                                ),
                            )
                        }
                        MessageHost(graph.appMessages)
                    }
                }
            }
        }
    }
}

/** The app's navigator, which also follows [newLinks] and the logout. */
@Composable
private fun rememberAppNavigator(graph: AppGraphBase, openedLink: NavKey?, newLinks: Flow<NavKey>): Navigator {
    val configuration = remember(graph) { navSavedStateConfiguration(graph.navKeySerializers) }
    val navigator = rememberNavigator(TopLevelDestinations.map { it.key }, configuration, openedLink)
    StartOverAtLogout(graph.session, navigator)
    LaunchedEffect(navigator, newLinks) { newLinks.collect(navigator::openLink) }
    return navigator
}

/**
 * Opens a link to one of AniList's pages on [navigator] and returns true, if the app has that page too. The links of a
 * description go through it, on the desktop as well.
 */
@Composable
private fun rememberInAppLinks(graph: AppGraphBase, navigator: Navigator): (String) -> Boolean {
    // Few visits open a link, so the codec is made for the first one.
    val codec by remember(graph) { lazy { DeepLinkCodec(graph.navKeySerializers) } }
    return remember(graph, navigator) {
        { url -> codec.decodeAniListLink(url)?.let(navigator::openLink) != null }
    }
}

/**
 * Leaves the screens that a Viewer had open once they are a Guest. It follows the Session and not the dialog that asked,
 * which may be gone by then. Whose screens they are is saved with them: the process may end between a logout in the
 * background and the user's return.
 */
@Composable
private fun StartOverAtLogout(session: Session, navigator: Navigator) {
    var ofViewer by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(session, navigator) {
        session.state.collect { state ->
            val guest = state == SessionState.Guest
            if (guest && ofViewer) navigator.startOver()
            ofViewer = !guest
        }
    }
}

@Composable
private fun entryDecorators(): List<NavEntryDecorator<NavKey>> = listOf(
    rememberSaveableStateHolderNavEntryDecorator(),
    // Gives each entry its own ViewModels, and clears them when the entry leaves its back stack.
    rememberViewModelStoreNavEntryDecorator(),
    // Tells each screen's covers whether it comes or goes, so that they can fly from one to the other.
    remember {
        NavEntryDecorator { entry -> CoverFlightScreen(LocalNavAnimatedContentScope.current) { entry.Content() } }
    },
)

/** What the user picked for how the app looks, in the design system's names. */
@Immutable
private data class Look(val themeMode: ThemeMode, val colorSource: ColorSource, val pureBlack: Boolean)

private fun SettingsRepository.look(): Flow<Look> = combine(theme(), color(), pureBlack()) { theme, color, pureBlack ->
    Look(theme.toThemeMode(), color.toColorSource(), pureBlack)
}

/**
 * How the app looks, or null while nothing may be drawn yet: until that has been read from the settings file, so the
 * app never shows in the wrong theme first, and until the Session is known, so a Viewer never sees a Guest's app first.
 * Both are quick.
 */
@Composable
private fun lookOnceStarted(graph: AppGraphBase): Look? {
    val look by remember(graph) { graph.settingsRepository.look() }.collectAsState(initial = null)
    val sessionKnown by produceState(initialValue = false, graph) {
        graph.session.awaitState()
        value = true
    }
    return look.takeIf { sessionKnown }
}

/**
 * Gives [content] what the screens read from the app around them: their ViewModels, whether to blur adult covers, how
 * long AniList wants the app to wait, whether there is a network, and what opens a link within the app.
 */
@Composable
private fun ProvideToScreens(graph: AppGraphBase, navigator: Navigator, content: @Composable () -> Unit) {
    val blurAdultCovers by remember(graph) { graph.deviceSettings.blurAdultCovers }
        .collectAsState(initial = DeviceSettings.Defaults.BLUR_ADULT_COVERS)
    val aniListCountdown = remember(graph) { graph.aniListLockout.countdown(graph.clock) }
    val online = remember(graph) { flow { emitAll(graph.connectivity().online) } }
    CompositionLocalProvider(
        LocalMetroViewModelFactory provides graph.metroViewModelFactory,
        LocalBlurAdultCovers provides blurAdultCovers,
        LocalAniListCountdown provides aniListCountdown,
        LocalOnline provides online,
        LocalInAppLinks provides rememberInAppLinks(graph, navigator),
        content = content,
    )
}

/**
 * A screen the navigation bar or rail leads to, and the [shortcut] that opens it, if its position has one. The smoke
 * test's flow, `.maestro/smoke.yaml`, finds its item by [testTag].
 */
internal class TopLevelDestination(
    val key: NavKey,
    val label: StringResource,
    val icon: AppIcons,
    val shortcut: KeyboardShortcut?,
    val testTag: String,
)

/**
 * The icon of [destination] in the bar or rail, filled while it is [selected]. The label below it already names the
 * destination, so the icon has no description, and its tooltip is there to show the destination's shortcut.
 */
@Composable
private fun DestinationIcon(destination: TopLevelDestination, selected: Boolean) {
    val icon = @Composable { Icon(destination.icon.painter(filled = selected), contentDescription = null) }
    val shortcut = destination.shortcut
    if (shortcut == null) {
        icon()
    } else {
        Tooltip(withShortcut(stringResource(destination.label), shortcut), content = icon)
    }
}

/** The destinations in the navigation bar or rail, in order. The first is where the app opens and back leads. */
internal val TopLevelDestinations = listOf(
    TopLevelDestination(
        HomeKey,
        Res.string.destination_home,
        AppIcons.Home,
        AppShortcuts.destination(0),
        testTag = "app-home",
    ),
    TopLevelDestination(
        LibraryKey,
        Res.string.destination_library,
        AppIcons.Library,
        AppShortcuts.destination(1),
        testTag = "app-library",
    ),
    TopLevelDestination(
        DiscoverKey,
        Res.string.destination_discover,
        AppIcons.Discover,
        AppShortcuts.destination(2),
        testTag = "app-discover",
    ),
    TopLevelDestination(
        ProfileKey,
        Res.string.destination_profile,
        AppIcons.Profile,
        AppShortcuts.destination(3),
        testTag = "app-profile",
    ),
)

/** The design system's name for the theme the user picked. */
private fun ThemeSetting.toThemeMode(): ThemeMode = when (this) {
    ThemeSetting.System -> ThemeMode.System
    ThemeSetting.Light -> ThemeMode.Light
    ThemeSetting.Dark -> ThemeMode.Dark
}

/**
 * One screen fades into the next. By itself `NavDisplay` does so on Android only. On the desktop it changes them at once,
 * and a cover would have no screen left to fly from.
 */
private val ScreenFade: ContentTransform =
    fadeIn(tween(ScreenFadeMillis)) togetherWith fadeOut(tween(ScreenFadeMillis))

/** How long one screen takes to fade into the next. */
internal expect val ScreenFadeMillis: Int

/** The line between the list and the detail on a wide window. */
private val PaneSeparator: @Composable () -> Unit = { VerticalDivider() }
