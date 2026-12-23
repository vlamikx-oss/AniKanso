// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.app.shared

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.material3.Icon
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import coil3.compose.setSingletonImageLoaderFactory
import dev.vlamikx.anikanso.app.shared.generated.resources.Res
import dev.vlamikx.anikanso.app.shared.generated.resources.destination_discover
import dev.vlamikx.anikanso.app.shared.generated.resources.destination_profile
import dev.vlamikx.anikanso.app.shared.generated.resources.destination_settings
import dev.vlamikx.anikanso.core.designsystem.component.AdaptiveNavigationScaffold
import dev.vlamikx.anikanso.core.designsystem.component.LocalBlurAdultCovers
import dev.vlamikx.anikanso.core.designsystem.component.NavigationLabel
import dev.vlamikx.anikanso.core.designsystem.component.Tooltip
import dev.vlamikx.anikanso.core.designsystem.icon.AppIcons
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.designsystem.theme.ThemeMode
import dev.vlamikx.anikanso.core.navigation.Navigator
import dev.vlamikx.anikanso.core.navigation.navSavedStateConfiguration
import dev.vlamikx.anikanso.core.navigation.rememberListDetailSceneStrategy
import dev.vlamikx.anikanso.core.ui.AppShortcuts
import dev.vlamikx.anikanso.core.ui.KeyboardShortcut
import dev.vlamikx.anikanso.core.ui.KeyboardShortcutRoot
import dev.vlamikx.anikanso.core.ui.KeyboardShortcutState
import dev.vlamikx.anikanso.core.ui.LocalAniListCountdown
import dev.vlamikx.anikanso.core.ui.countdown
import dev.vlamikx.anikanso.core.ui.withShortcut
import dev.vlamikx.anikanso.feature.discover.api.DiscoverKey
import dev.vlamikx.anikanso.feature.profile.api.ProfileKey
import dev.vlamikx.anikanso.feature.settings.api.DeviceSettings
import dev.vlamikx.anikanso.feature.settings.api.SettingsKey
import dev.vlamikx.anikanso.feature.settings.domain.ThemeSetting
import dev.zacsweers.metrox.viewmodel.LocalMetroViewModelFactory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * The whole app, shared by Android and desktop.
 *
 * [openedLink] is the screen a deep link opened the app on, and [newLinks] are the ones that arrive while it runs.
 * Desktop has no deep links (ADR-0048). [shortcuts] tells what each keyboard shortcut runs, for the desktop menu bar.
 */
@Composable
fun App(
    graph: AppGraphBase,
    modifier: Modifier = Modifier,
    openedLink: NavKey? = null,
    newLinks: Flow<NavKey> = emptyFlow(),
    shortcuts: KeyboardShortcutState = remember { KeyboardShortcutState() },
) {
    setSingletonImageLoaderFactory(graph.imageLoaderFactory::newImageLoader)

    val theme = themeOnceStarted(graph) ?: return

    AniKansoTheme(themeMode = theme.toThemeMode()) {
        ProvideToScreens(graph) {
            val configuration = remember(graph) { navSavedStateConfiguration(graph.navKeySerializers) }

            // The opened link only counts for a new back stack: a restored one already holds it.
            @Suppress("SpreadOperator") // The API takes varargs; the copy is a few keys, once.
            val backStack = rememberNavBackStack(configuration, *deepLinkBackStack(openedLink).toTypedArray())
            val navigator = remember(backStack) { Navigator(backStack) }
            LaunchedEffect(navigator, newLinks) {
                newLinks.collect { link -> navigator.replaceAll(deepLinkBackStack(link)) }
            }
            val entryProvider = remember(graph, navigator) {
                entryProvider<NavKey> {
                    graph.entryInstallers.forEach { installer -> with(installer) { install(navigator) } }
                }
            }

            // Ctrl+1, Ctrl+2 and so on open the destinations, as their items in the bar or rail do. The screens add
            // their own shortcuts, such as back.
            val destinationShortcuts = remember(navigator) {
                TopLevelDestinations.mapNotNull { destination ->
                    destination.shortcut?.let { it to { navigator.replaceRoot(destination.key) } }
                }.toMap()
            }
            KeyboardShortcutRoot(destinationShortcuts, modifier, state = shortcuts) {
                // A bar on a narrow window, a rail on a wide one. Picking a destination makes it the only screen.
                AdaptiveNavigationScaffold(
                    navigationItems = {
                        TopLevelDestinations.forEach { destination ->
                            val selected = backStack.firstOrNull() == destination.key
                            item(
                                selected = selected,
                                onClick = { navigator.replaceRoot(destination.key) },
                                icon = { DestinationIcon(destination, selected) },
                                label = { NavigationLabel(stringResource(destination.label)) },
                                modifier = Modifier.pointerHoverIcon(PointerIcon.Hand),
                            )
                        }
                    },
                ) {
                    // The rail takes part of a wide window, so the panes count only the width left beside it.
                    BoxWithConstraints {
                        NavDisplay(
                            backStack = backStack,
                            onBack = navigator::back,
                            // Shows a list entry and a detail entry side by side when there is room for both, and
                            // one at a time when there isn't. The entries say which is which with their metadata.
                            sceneStrategies = listOf(
                                rememberListDetailSceneStrategy(
                                    paneSeparator = PaneSeparator,
                                    availableWidth = maxWidth,
                                ),
                            ),
                            entryDecorators = listOf(
                                rememberSaveableStateHolderNavEntryDecorator(),
                                // Gives each entry its own ViewModels, and clears them when the entry leaves the back
                                // stack.
                                rememberViewModelStoreNavEntryDecorator(),
                            ),
                            entryProvider = entryProvider,
                        )
                    }
                }
            }
        }
    }
}

/**
 * The theme, or null while nothing may be drawn yet: until the theme has been read from the settings file, so the app
 * never shows in the wrong theme first, and until the Session is known, so a Viewer never sees a Guest's app first.
 * Both are quick.
 */
@Composable
private fun themeOnceStarted(graph: AppGraphBase): ThemeSetting? {
    val theme by remember(graph) { graph.settingsRepository.theme() }.collectAsState(initial = null)
    val sessionKnown by produceState(initialValue = false, graph) {
        graph.session.awaitState()
        value = true
    }
    return theme.takeIf { sessionKnown }
}

/**
 * Gives [content] what the screens read from the app around them: their ViewModels, whether to blur adult covers, and
 * how long AniList wants the app to wait.
 */
@Composable
private fun ProvideToScreens(graph: AppGraphBase, content: @Composable () -> Unit) {
    val blurAdultCovers by remember(graph) { graph.deviceSettings.blurAdultCovers }
        .collectAsState(initial = DeviceSettings.Defaults.BLUR_ADULT_COVERS)
    val aniListCountdown = remember(graph) { graph.aniListLockout.countdown(graph.clock) }
    CompositionLocalProvider(
        LocalMetroViewModelFactory provides graph.metroViewModelFactory,
        LocalBlurAdultCovers provides blurAdultCovers,
        LocalAniListCountdown provides aniListCountdown,
        content = content,
    )
}

/** A screen the navigation bar or rail leads to, and the [shortcut] that opens it, if its position has one. */
internal class TopLevelDestination(
    val key: NavKey,
    val label: StringResource,
    val icon: AppIcons,
    val shortcut: KeyboardShortcut?,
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

/** The destinations in the navigation bar or rail, in order. The first is the screen the app opens on. */
internal val TopLevelDestinations = listOf(
    TopLevelDestination(
        DiscoverKey,
        Res.string.destination_discover,
        AppIcons.Discover,
        AppShortcuts.destination(0),
    ),
    TopLevelDestination(
        ProfileKey,
        Res.string.destination_profile,
        AppIcons.Profile,
        AppShortcuts.destination(1),
    ),
    TopLevelDestination(
        SettingsKey,
        Res.string.destination_settings,
        AppIcons.Settings,
        AppShortcuts.destination(2),
    ),
)

/** The design system's name for the theme the user picked. */
private fun ThemeSetting.toThemeMode(): ThemeMode = when (this) {
    ThemeSetting.System -> ThemeMode.System
    ThemeSetting.Light -> ThemeMode.Light
    ThemeSetting.Dark -> ThemeMode.Dark
}

/** The first screen. */
private val StartKey: NavKey = TopLevelDestinations.first().key

/**
 * The back stack a deep link to [link] opens: [link] above the first screen, so back leads there and two panes show
 * both. No link, or a link to the first screen, opens the first screen alone.
 */
private fun deepLinkBackStack(link: NavKey?): List<NavKey> = listOfNotNull(StartKey, link?.takeIf { it != StartKey })

/** The line between the list and the detail on a wide window. */
private val PaneSeparator: @Composable () -> Unit = { VerticalDivider() }
