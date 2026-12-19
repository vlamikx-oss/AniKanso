// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

// PROTOTYPE (wayfinder ticket 13, Design language). Throwaway code on `prototype/13-design-language`, never merged.
//
// Three design languages for AniKanso, switchable with the floating bar at the bottom (or ← and →), over the same
// live AniList titles and an invented Library: A "Shelf", B "Ink", C "Poster". The strip at the top is the
// prototype's own controls, not part of any design. Run: ./gradlew :app:desktop:runDesignPrototype

package dev.vlamikx.anikanso.app.desktop.prototype

import org.jetbrains.compose.resources.decodeToSvgPainter
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import coil3.ImageLoader
import coil3.compose.setSingletonImageLoaderFactory
import coil3.network.ktor3.KtorNetworkFetcherFactory
import coil3.request.crossfade
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

enum class Screen(val label: String) {
    Icon("Icon"), Theme("Theme tokens"), Home("Home"), Library("Library"), Discover("Discover"), Details("Media details"),
    // Round two (wayfinder ticket 24).
    Profile("Profile"), Sheet("Edit-entry sheet"), Login("Login"), States("States"), Search("Search"), Credits("Credits"), Inbox("Inbox"),
}

/** The screen on show, read by the window's arrow keys. */
val CurrentScreen = mutableStateOf(Screen.Home)
enum class Frame(val label: String, val width: Dp?) { Phone("Phone 412", 412.dp), Tablet("Tablet 840", 840.dp), Full("Full window", null) }
enum class ListLayout { Standard, Compact }

/** What every variant screen reads, and the few things it can do. */
class Ui(
    val catalogue: Catalogue,
    val layout: ListLayout,
    val guest: Boolean,
    val width: Dp,
    val open: (Media) -> Unit,
    val back: () -> Unit,
    val goTo: (Screen) -> Unit,
    val setLayout: (ListLayout) -> Unit,
    private val bumps: SnapshotStateMap<Int, Int>,
) {
    val wide: Boolean get() = width >= 600.dp

    /** This session's +1s, standing in for Pending edits. */
    val pending: Int get() = bumps.size

    /** The entry with this session's +1s applied; it completes at the total, as the Library would. */
    fun live(entry: Entry): Entry {
        val progress = bumps[entry.media.id] ?: return entry
        val total = entry.media.total
        val status = if (total != null && progress >= total) EntryStatus.Completed else entry.status
        return entry.copy(progress = progress, status = status, updatedAt = nowSeconds())
    }

    fun plusOne(entry: Entry) {
        val e = live(entry)
        if (e.canIncrement) bumps[entry.media.id] = e.progress + 1
    }

    fun entryFor(media: Media): Entry? = catalogue.entry(media.id)?.let(::live)
}

interface VariantScreens {
    @Composable fun Home(ui: Ui)
    @Composable fun Library(ui: Ui)
    @Composable fun Discover(ui: Ui)
    @Composable fun Details(ui: Ui, media: Media)
}

fun screensFor(variant: Variant): VariantScreens = when (variant) {
    Variant.A -> ShelfScreens
    Variant.F -> ShelfScreens
    Variant.B -> InkScreens
    Variant.C -> PosterScreens
}

fun main() = application {
    val state = rememberWindowState(size = DpSize(1360.dp, 980.dp))
    var variant by remember { mutableStateOf(Variant.F) }
    // The pick's icon, concept 2, as the window's icon. The application scope has no density, so it's fixed here.
    val icon = remember {
        Thread.currentThread().contextClassLoader.getResource("prototype/icons/icon2-desktop.svg")!!.readBytes()
            .decodeToSvgPainter(androidx.compose.ui.unit.Density(1f))
    }
    Window(
        icon = icon,
        onCloseRequest = ::exitApplication,
        state = state,
        title = "AniKanso · design language prototype (wayfinder 13)",
        onPreviewKeyEvent = { event ->
            if (event.type != KeyEventType.KeyDown) return@Window false
            if (Proto.textFocused) return@Window false
            val delta = when (event.key) { Key.DirectionLeft -> -1; Key.DirectionRight -> 1; else -> return@Window false }
            // On a round-two screen the arrows switch its options; elsewhere, the languages.
            if (CurrentScreen.value in RoundTwoScreens) Proto.cycle(CurrentScreen.value, delta)
            else variant = Variant.entries[(variant.ordinal + Variant.entries.size + delta) % Variant.entries.size]
            true
        },
    ) {
        setSingletonImageLoaderFactory { context ->
            ImageLoader.Builder(context).components { add(KtorNetworkFetcherFactory()) }.crossfade(true).build()
        }
        PrototypeRoot(variant, onVariant = { variant = it })
    }
}

@Composable
internal fun PrototypeRoot(variant: Variant, onVariant: (Variant) -> Unit) {
    var catalogue by remember { mutableStateOf<Catalogue?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var attempt by remember { mutableIntStateOf(0) }
    LaunchedEffect(attempt) {
        error = null
        try {
            catalogue = withContext(Dispatchers.IO) { loadCatalogue() }
        } catch (e: Exception) {
            error = e.message ?: e.toString()
        }
    }
    val loaded = catalogue
    if (loaded == null) {
        MaterialTheme(darkColorScheme()) {
            Surface(Modifier.fillMaxSize()) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    if (error == null) {
                        CircularProgressIndicator()
                        Text("Loading titles from AniList…", Modifier.padding(16.dp))
                    } else {
                        Text("Couldn't load from AniList: $error", Modifier.padding(16.dp))
                        TextButton(onClick = { attempt++ }) { Text("Retry") }
                    }
                }
            }
        }
        return
    }

    var screen by CurrentScreen
    var frame by remember { mutableStateOf(Frame.Phone) }
    var dark by remember { mutableStateOf(false) }
    var amoled by remember { mutableStateOf(false) }
    var source by remember { mutableStateOf(ColorSource.Brand) }
    var brand by remember { mutableIntStateOf(0) }
    var wallpaper by remember { mutableIntStateOf(0) }
    var accent by remember { mutableIntStateOf(5) }
    var layout by remember { mutableStateOf(ListLayout.Standard) }
    var guest by remember { mutableStateOf(false) }
    var hero by remember { mutableIntStateOf(0) }
    var opened by remember { mutableStateOf<Media?>(null) }
    val bumps = remember { mutableStateMapOf<Int, Int>() }

    val seed = when (source) {
        ColorSource.Brand -> BrandSeeds[brand].color
        ColorSource.Wallpaper -> WallpaperSeeds[wallpaper].color
        ColorSource.Accent -> AccentSeeds[accent].color
    }
    val tokens = remember(variant) { tokensFor(variant) }
    // Android builds a wallpaper scheme as TonalSpot whatever the variant proposes; a brand or accent seed follows
    // the variant's palette style.
    val style = if (source == ColorSource.Wallpaper) com.materialkolor.PaletteStyle.TonalSpot else tokens.appStyle
    val scheme = remember(seed, dark, amoled, style) { schemeFrom(seed, dark, style, amoled) }

    Column(Modifier.fillMaxSize().background(Color(0xFF2B2B2E))) {
        ControlStrip(
            screen = screen, onScreen = { screen = it; opened = null },
            frame = frame, onFrame = { frame = it },
            dark = dark, onDark = { dark = it },
            amoled = amoled, onAmoled = { amoled = it },
            source = source, onSource = { source = it },
            swatchIndex = when (source) { ColorSource.Brand -> brand; ColorSource.Wallpaper -> wallpaper; ColorSource.Accent -> accent },
            onSwatch = { i -> when (source) { ColorSource.Brand -> brand = i; ColorSource.Wallpaper -> wallpaper = i; ColorSource.Accent -> accent = i } },
            layout = layout, onLayout = { layout = it },
            guest = guest, onGuest = { guest = it },
            heroes = loaded.heroes, hero = hero, onHero = { hero = it; screen = Screen.Details; opened = null },
        )
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
            // A framed phone or tablet stops above the switcher; the full window runs under it.
            val frameModifier = frame.width?.let { Modifier.width(it).fillMaxHeight().padding(top = 12.dp, bottom = 76.dp) }
                ?: Modifier.fillMaxSize()
            CompositionLocalProvider(LocalDark provides dark, LocalAmoled provides amoled) {
                PrototypeTheme(scheme, tokens) {
                    Surface(
                        frameModifier.clip(RoundedCornerShape(if (frame.width != null) 20.dp else 0.dp)),
                        color = MaterialTheme.colorScheme.background,
                    ) {
                        BoxWithConstraints {
                            val ui = Ui(
                                catalogue = loaded,
                                layout = layout,
                                guest = guest,
                                width = maxWidth,
                                open = { opened = it },
                                back = { opened = null; if (screen == Screen.Details) screen = Screen.Home },
                                goTo = { screen = it; opened = null },
                                setLayout = { layout = it },
                                bumps = bumps,
                            )
                            AppFrame(variant, screen, ui, opened, loaded.heroes.getOrNull(hero)?.media)
                        }
                    }
                }
            }
            val r2 = RoundTwoScreens[screen]
            if (r2 != null && opened == null) {
                OptionSwitcher(screen, r2, Modifier.align(Alignment.BottomCenter).padding(bottom = 14.dp))
            } else {
                VariantSwitcher(variant, onVariant, Modifier.align(Alignment.BottomCenter).padding(bottom = 14.dp))
            }
        }
    }
}

@Composable
internal fun AppFrame(variant: Variant, screen: Screen, ui: Ui, opened: Media?, hero: Media?) {
    val screens = screensFor(variant)
    val content: @Composable () -> Unit = {
        when {
            opened != null -> screens.Details(ui, opened)
            screen == Screen.Details && hero != null -> screens.Details(ui, hero)
            screen == Screen.Home -> screens.Home(ui)
            screen == Screen.Library -> screens.Library(ui)
            screen == Screen.Discover -> screens.Discover(ui)
            screen in RoundTwoScreens -> RoundTwoContent(screen, ui)
            screen == Screen.Icon -> IconScreen(variant)
            screen == Screen.Theme -> ThemeTokensScreen(variant, ui)
            else -> Unit
        }
    }
    // Round-two overlays (the sheet, the picker sheet, a dialog) cover the navigation: they draw it themselves beneath.
    val overlay = opened == null && (
        (screen == Screen.Sheet && Proto.partOf(screen) != 5) ||
            (screen == Screen.Search && Proto.partOf(screen) == 3) ||
            (screen == Screen.Login && Proto.partOf(screen) == 4)
        )
    val showsNavigation = screen !in setOf(Screen.Icon, Screen.Theme) && !overlay
    if (!showsNavigation) return content()
    val selected = when (screen) {
        Screen.Details, Screen.Login, Screen.States, Screen.Credits, Screen.Inbox -> Screen.Home
        Screen.Sheet -> Screen.Library
        Screen.Search -> Screen.Discover
        else -> screen
    }
    WithNavigation(variant, ui, selected, content)
}

@Composable
internal fun WithNavigation(variant: Variant, ui: Ui, selected: Screen, content: @Composable () -> Unit) {
    if (ui.wide) {
        Row(Modifier.fillMaxSize()) {
            AppRail(variant, selected, ui.goTo)
            if (variant == Variant.B) VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Box(Modifier.weight(1f)) { content() }
        }
    } else {
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f)) { content() }
            AppBar(variant, selected, ui.goTo)
        }
    }
}

private data class Destination(val screen: Screen, val label: String, val icon: ImageVector, val selectedIcon: ImageVector)

private val Destinations = listOf(
    Destination(Screen.Home, "Home", Icons.Outlined.Home, Icons.Rounded.Home),
    Destination(Screen.Library, "Library", Icons.Outlined.VideoLibrary, Icons.Rounded.VideoLibrary),
    Destination(Screen.Discover, "Discover", Icons.Outlined.Explore, Icons.Rounded.Explore),
    Destination(Screen.Profile, "Profile", Icons.Outlined.Person, Icons.Rounded.Person),
)

@Composable
private fun AppBar(variant: Variant, selected: Screen, goTo: (Screen) -> Unit) {
    val cs = MaterialTheme.colorScheme
    Column {
        if (variant == Variant.B) HorizontalDivider(color = cs.outlineVariant)
        NavigationBar(
            containerColor = when (variant) {
                Variant.A, Variant.F -> cs.surfaceContainer
                Variant.B -> cs.surface
                Variant.C -> cs.surfaceContainerHigh
            },
            tonalElevation = 0.dp,
        ) {
            Destinations.forEach { d ->
                val isSelected = d.screen == selected
                NavigationBarItem(
                    selected = isSelected,
                    onClick = { goTo(d.screen) },
                    icon = { Icon(if (isSelected) d.selectedIcon else d.icon, contentDescription = null) },
                    label = { Text(d.label, fontWeight = if (isSelected && variant == Variant.C) FontWeight.Bold else null) },
                    colors = if (variant == Variant.B) {
                        NavigationBarItemDefaults.colors(
                            indicatorColor = Color.Transparent,
                            selectedIconColor = cs.primary,
                            selectedTextColor = cs.primary,
                        )
                    } else {
                        NavigationBarItemDefaults.colors()
                    },
                )
            }
        }
    }
}

@Composable
private fun AppRail(variant: Variant, selected: Screen, goTo: (Screen) -> Unit) {
    val cs = MaterialTheme.colorScheme
    NavigationRail(
        containerColor = when (variant) {
            Variant.A, Variant.F -> cs.surfaceContainer
            Variant.B -> cs.surface
            Variant.C -> cs.surfaceContainerHigh
        },
    ) {
        Spacer(Modifier.height(12.dp))
        Destinations.forEach { d ->
            val isSelected = d.screen == selected
            NavigationRailItem(
                selected = isSelected,
                onClick = { goTo(d.screen) },
                icon = { Icon(if (isSelected) d.selectedIcon else d.icon, contentDescription = null) },
                label = { Text(d.label) },
                colors = if (variant == Variant.B) {
                    NavigationRailItemDefaults.colors(indicatorColor = Color.Transparent, selectedIconColor = cs.primary, selectedTextColor = cs.primary)
                } else {
                    NavigationRailItemDefaults.colors()
                },
            )
        }
    }
}

@Composable
private fun OptionSwitcher(screen: Screen, r2: RoundTwoScreen, modifier: Modifier = Modifier) {
    val i = Proto.optionOf(screen)
    val option = r2.current[i]
    Row(
        modifier
            .shadow(12.dp, RoundedCornerShape(50))
            .clip(RoundedCornerShape(50))
            .background(Color(0xF0101012))
            .border(1.dp, Color(0xFF444448), RoundedCornerShape(50))
            .padding(horizontal = 6.dp, vertical = 4.dp)
            .widthIn(max = 720.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            Icons.AutoMirrored.Rounded.KeyboardArrowLeft, "Previous option", tint = Color.White,
            modifier = Modifier.clip(CircleShape).clickable { Proto.cycle(screen, -1) }.padding(6.dp),
        )
        Column(Modifier.weight(1f, fill = false).padding(horizontal = 10.dp, vertical = 2.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("${screen.label} · option ${i + 1} of ${r2.current.size} · ${option.label}", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Text(option.pitch, color = StripDim, fontSize = 11.sp, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        }
        Icon(
            Icons.AutoMirrored.Rounded.KeyboardArrowRight, "Next option", tint = Color.White,
            modifier = Modifier.clip(CircleShape).clickable { Proto.cycle(screen, 1) }.padding(6.dp),
        )
    }
}

// --- The prototype's own controls (not part of any design) -------------------------------------------------------

private val StripText = Color(0xFFE8E8EA)
internal val StripDim = Color(0xFF9A9AA0)
private val StripOn = Color(0xFFFFD54F)

@Composable
private fun ControlStrip(
    screen: Screen, onScreen: (Screen) -> Unit,
    frame: Frame, onFrame: (Frame) -> Unit,
    dark: Boolean, onDark: (Boolean) -> Unit,
    amoled: Boolean, onAmoled: (Boolean) -> Unit,
    source: ColorSource, onSource: (ColorSource) -> Unit,
    swatchIndex: Int, onSwatch: (Int) -> Unit,
    layout: ListLayout, onLayout: (ListLayout) -> Unit,
    guest: Boolean, onGuest: (Boolean) -> Unit,
    heroes: List<MediaDetails>, hero: Int, onHero: (Int) -> Unit,
) {
    Column(
        Modifier.fillMaxWidth().background(Color(0xFF18181A)).padding(horizontal = 12.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(Modifier.horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically) {
            StripLabel("PROTOTYPE · screen")
            Screen.entries.filter { it != Screen.Details }.forEach { s ->
                StripToggle(s.label, screen == s) { onScreen(s) }
            }
            StripLabel("details of")
            heroes.forEachIndexed { i, d ->
                StripToggle(d.media.title.take(22), screen == Screen.Details && hero == i) { onHero(i) }
            }
        }
        RoundTwoStrip(screen)
        Row(Modifier.horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically) {
            StripLabel("frame")
            Frame.entries.forEach { f -> StripToggle(f.label, frame == f) { onFrame(f) } }
            StripLabel("theme")
            StripToggle("Dark", dark) { onDark(!dark) }
            StripToggle("AMOLED black", amoled && dark) { onAmoled(!amoled); if (!amoled) onDark(true) }
            StripLabel("colour")
            ColorSource.entries.forEach { s -> StripToggle(s.label, source == s) { onSource(s) } }
            val swatches = when (source) {
                ColorSource.Brand -> BrandSeeds
                ColorSource.Wallpaper -> WallpaperSeeds
                ColorSource.Accent -> AccentSeeds
            }
            swatches.forEachIndexed { i, sw ->
                Box(
                    Modifier.padding(horizontal = 3.dp).size(18.dp).clip(CircleShape).background(sw.color)
                        .border(2.dp, if (i == swatchIndex) StripOn else Color.Transparent, CircleShape)
                        .clickable { onSwatch(i) },
                )
            }
            Text(swatches[swatchIndex.coerceIn(swatches.indices)].name, color = StripDim, fontSize = 12.sp, modifier = Modifier.padding(start = 4.dp))
            StripLabel("list")
            ListLayout.entries.forEach { l -> StripToggle(l.name, layout == l) { onLayout(l) } }
            StripLabel("as")
            StripToggle("Viewer", !guest) { onGuest(false) }
            StripToggle("Guest", guest) { onGuest(true) }
        }
    }
}

@Composable
internal fun StripLabel(text: String) {
    Text(text, color = StripDim, fontSize = 11.sp, modifier = Modifier.padding(start = 10.dp, end = 4.dp))
}

@Composable
internal fun StripToggle(text: String, on: Boolean, onClick: () -> Unit) {
    Text(
        text,
        color = if (on) Color.Black else StripText,
        fontSize = 12.sp,
        modifier = Modifier
            .padding(horizontal = 2.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(if (on) StripOn else Color(0xFF2C2C30))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 3.dp),
    )
}

@Composable
private fun VariantSwitcher(variant: Variant, onVariant: (Variant) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier
            .shadow(12.dp, RoundedCornerShape(50))
            .clip(RoundedCornerShape(50))
            .background(Color(0xF0101012))
            .border(1.dp, Color(0xFF444448), RoundedCornerShape(50))
            .padding(horizontal = 6.dp, vertical = 4.dp)
            .widthIn(max = 640.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            Icons.AutoMirrored.Rounded.KeyboardArrowLeft, "Previous variant", tint = Color.White,
            modifier = Modifier.clip(CircleShape).clickable { onVariant(Variant.entries[(variant.ordinal + Variant.entries.size - 1) % Variant.entries.size]) }.padding(6.dp),
        )
        Column(Modifier.weight(1f, fill = false).padding(horizontal = 10.dp, vertical = 2.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("${variant.key} · ${variant.label}", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Text(variant.pitch, color = StripDim, fontSize = 11.sp, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        }
        Icon(
            Icons.AutoMirrored.Rounded.KeyboardArrowRight, "Next variant", tint = Color.White,
            modifier = Modifier.clip(CircleShape).clickable { onVariant(Variant.entries[(variant.ordinal + 1) % Variant.entries.size]) }.padding(6.dp),
        )
    }
}
