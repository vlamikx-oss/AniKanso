// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

// PROTOTYPE (wayfinder ticket 13, Design language). Throwaway. Renders every variant and screen to PNG, headless, for
// a contact sheet: ./gradlew :app:desktop:prototypeSnapshots -Pout=<dir> [-Pdark=true] [-Playout=Compact]

package dev.vlamikx.anikanso.app.desktop.prototype

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Density
import androidx.compose.ui.use
import coil3.ImageLoader
import coil3.compose.setSingletonImageLoaderFactory
import coil3.network.ktor3.KtorNetworkFetcherFactory
import org.jetbrains.skia.EncodedImageFormat
import java.io.File

fun main(args: Array<String>) {
    val out = File(args.getOrElse(0) { "build/prototype-snapshots" }).apply { mkdirs() }
    val only = args.getOrNull(7)?.takeIf { it.isNotBlank() }?.split(",")?.map(Variant::valueOf) ?: Variant.entries
    if (args.getOrNull(4) == "Shell") return shell(out, only)
    val dark = args.getOrNull(1).toBoolean()
    val layout = ListLayout.valueOf(args.getOrElse(2) { "Standard" })
    val width = args.getOrElse(3) { "412" }.toInt()
    val screens = args.getOrElse(4) { "Home,Library,Discover,Details,Icon,Theme" }.split(",").map(Screen::valueOf)
    val heroIndex = args.getOrElse(5) { "0" }.toInt()
    val guest = args.getOrNull(6).toBoolean()
    val catalogue = loadCatalogue()
    val scale = 2f
    for (variant in only) for (screen in screens) {
        val tokens = tokensFor(variant)
        val scheme = schemeFrom(BrandSeeds[0].color, dark, tokens.appStyle, amoled = false)
        val height = if (screen == Screen.Details || screen == Screen.Theme || screen == Screen.Icon) 2000 else 900
        ImageComposeScene((width * scale).toInt(), (height * scale).toInt(), Density(scale)) {
            setSingletonImageLoaderFactory { ctx -> ImageLoader.Builder(ctx).components { add(KtorNetworkFetcherFactory()) }.build() }
            val bumps = remember { mutableStateMapOf<Int, Int>() }
            CompositionLocalProvider(LocalDark provides dark, LocalAmoled provides false) {
                PrototypeTheme(scheme, tokens) {
                    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                        BoxWithConstraints {
                            val ui = Ui(catalogue, layout, guest, maxWidth, {}, {}, {}, {}, bumps)
                            AppFrame(variant, screen, ui, opened = null, hero = catalogue.heroes[heroIndex].media)
                        }
                    }
                }
            }
        }.use { scene ->
            var t = 0L
            repeat(14) {
                scene.render(t * 1_000_000L)
                Thread.sleep(400)
                t += 400
            }
            val image = scene.render(t * 1_000_000L)
            val name = "${variant.key}-${screen.name}${if (dark) "-dark" else ""}${if (layout == ListLayout.Compact) "-compact" else ""}-$width${if (guest) "-guest" else ""}.png"
            File(out, name).writeBytes(image.encodeToData(EncodedImageFormat.PNG)!!.bytes)
            println("wrote $name")
        }
    }
    System.exit(0)
}

/** The whole window, controls and switcher included, as `runDesignPrototype` opens it. */
private fun shell(out: File, only: List<Variant>) {
    for (variant in only) {
        ImageComposeScene(1360, 980, Density(1f)) {
            setSingletonImageLoaderFactory { ctx -> ImageLoader.Builder(ctx).components { add(KtorNetworkFetcherFactory()) }.build() }
            PrototypeRoot(variant, onVariant = {})
        }.use { scene ->
            var t = 0L
            repeat(30) { scene.render(t * 1_000_000L); Thread.sleep(400); t += 400 }
            File(out, "shell-${variant.key}.png").writeBytes(scene.render(t * 1_000_000L).encodeToData(EncodedImageFormat.PNG)!!.bytes)
            println("wrote shell-${variant.key}.png")
        }
    }
    System.exit(0)
}
