// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.settings.presentation

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import com.mikepenz.aboutlibraries.Libs
import com.mikepenz.aboutlibraries.entity.Library
import com.mikepenz.aboutlibraries.ui.compose.LibraryDefaults
import com.mikepenz.aboutlibraries.ui.compose.m3.LibrariesContainer
import com.mikepenz.aboutlibraries.ui.compose.m3.style.m3VariantColors
import com.mikepenz.aboutlibraries.ui.compose.m3.style.m3VariantTextStyles
import com.mikepenz.aboutlibraries.ui.compose.util.author
import com.mikepenz.aboutlibraries.ui.compose.variant.LibraryDetailMode
import dev.vlamikx.anikanso.core.designsystem.component.ScreenScaffold
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.ui.BackButton
import dev.vlamikx.anikanso.feature.settings.presentation.generated.resources.Res
import dev.vlamikx.anikanso.feature.settings.presentation.generated.resources.licences_close
import dev.vlamikx.anikanso.feature.settings.presentation.generated.resources.licences_title
import org.jetbrains.compose.resources.stringResource

/** AniKanso and every library in it, each with its licence. A click on one opens the text of its licence. */
// `TopAppBar` is experimental in Material 3. Every opt-in is allowed where an API needs it (ADR-0014).
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LicencesScreen(state: LicencesState, onEvent: (LicencesEvent) -> Unit, modifier: Modifier = Modifier) {
    var openId by rememberSaveable { mutableStateOf<String?>(null) }
    ScreenScaffold(
        modifier = modifier.testTag(TestTags.LICENCES_SCREEN),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(Res.string.licences_title)) },
                navigationIcon = { BackButton(onClick = { onEvent(LicencesEvent.BackClicked) }) },
            )
        },
    ) { contentPadding ->
        LibraryList(state, onOpen = { openId = it.uniqueId }, contentPadding)
    }
    state.libraries.firstOrNull { it.uniqueId == openId }?.let { library ->
        LicenceDialog(library, onDismiss = { openId = null })
    }
}

@Composable
private fun LibraryList(state: LicencesState, onOpen: (Library) -> Unit, contentPadding: PaddingValues) {
    val libraries = remember(state) { Libs(state.libraries, state.libraries.flatMapTo(mutableSetOf()) { it.licenses }) }
    val typography = MaterialTheme.typography
    BoxWithConstraints(Modifier.fillMaxSize()) {
        // The list itself is as wide as the window, so the wheel also scrolls it from beside its one column.
        val side = ((maxWidth - SettingsMaxWidth) / 2).coerceAtLeast(0.dp)
        val direction = LocalLayoutDirection.current
        LibrariesContainer(
            libraries = libraries,
            modifier = Modifier.fillMaxSize().testTag(TestTags.LICENCES_LIST),
            contentPadding = PaddingValues(
                start = maxOf(side, contentPadding.calculateStartPadding(direction)),
                end = maxOf(side, contentPadding.calculateEndPadding(direction)),
                bottom = contentPadding.calculateBottomPadding(),
            ),
            // AboutLibraries' own colours for the licences follow the system's dark theme, not the app's.
            variantColors = LibraryDefaults.m3VariantColors(
                licenseBadgeContainer = MaterialTheme.colorScheme.secondaryContainer,
                licenseBadgeContent = MaterialTheme.colorScheme.onSecondaryContainer,
            ),
            // Its own sizes are smaller than the app's.
            variantTextStyles = LibraryDefaults.m3VariantTextStyles(
                nameTextStyle = typography.bodyLarge,
                authorTextStyle = typography.bodyMedium,
                versionTextStyle = typography.labelMedium,
                licenseTextStyle = typography.labelMedium,
            ),
            detailMode = LibraryDetailMode.None,
            onLibraryClick = { library ->
                onOpen(library)
                true
            },
        )
    }
}

/**
 * The text of each licence of [library]. AboutLibraries' own dialog reads the text as HTML on Android, which would lose
 * what stands in angle brackets, such as the addresses in the GPL.
 */
@Composable
internal fun LicenceDialog(library: Library, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    val focus = remember { FocusRequester() }
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(Res.string.licences_close)) } },
        modifier = modifier,
        title = { Text(library.name) },
        text = {
            // With the focus, so that Page Up and Page Down scroll it.
            LicenceText(
                library = library,
                modifier = Modifier.focusRequester(focus).verticalScroll(rememberScrollState()).focusable(),
            )
            LaunchedEffect(Unit) { focus.requestFocus() }
        },
    )
}

/** Who wrote [library], and the text of each of its licences. */
@Composable
internal fun LicenceText(library: Library, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(AniKansoTheme.spacing.medium)) {
        if (library.author.isNotBlank()) Text(library.author)
        library.licenses.forEach { licence ->
            Text(
                text = licence.name,
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleMedium,
            )
            val paragraphs = remember(licence) { paragraphsOf(licence.licenseContent.orEmpty()) }
            // One text each, so that a screen reader reads the licence in parts.
            paragraphs.forEach { Text(it) }
        }
    }
}

/** The paragraphs of a licence's [text], without the line breaks within them, which were made for 80 columns. */
internal fun paragraphsOf(text: String): List<String> = text.split(BlankLines)
    .map { paragraph -> paragraph.lines().joinToString(separator = " ") { it.trim() }.trim() }
    .filter { it.isNotEmpty() }

private val BlankLines = Regex("""\n\s*\n""")
