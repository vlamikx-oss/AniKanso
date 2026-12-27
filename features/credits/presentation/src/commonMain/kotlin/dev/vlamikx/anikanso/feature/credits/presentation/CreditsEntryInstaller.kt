// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.credits.presentation

import androidx.compose.runtime.Composable
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import dev.vlamikx.anikanso.core.model.PersonKind
import dev.vlamikx.anikanso.core.navigation.EntryInstaller
import dev.vlamikx.anikanso.core.navigation.Navigator
import dev.vlamikx.anikanso.core.ui.AppMessages
import dev.vlamikx.anikanso.feature.credits.api.CharacterKey
import dev.vlamikx.anikanso.feature.credits.api.StaffKey
import dev.vlamikx.anikanso.feature.credits.api.StudioKey
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.Inject

/** Adds the pages of characters, staff and studios. Each takes the whole window, however wide. */
@ContributesIntoSet(AppScope::class)
@Inject
internal class CreditsEntryInstaller(private val messages: AppMessages) : EntryInstaller {

    override fun EntryProviderScope<NavKey>.install(navigator: Navigator) {
        entry<CharacterKey> { key -> Person(PersonKind.CHARACTER, key.id, navigator) }
        entry<StaffKey> { key -> Person(PersonKind.STAFF, key.id, navigator) }
        entry<StudioKey> { key -> Person(PersonKind.STUDIO, key.id, navigator) }
    }

    @Composable
    private fun Person(kind: PersonKind, id: Int, navigator: Navigator) {
        PersonRoute(messages, kind, id, onBack = navigator::back, onOpen = navigator::navigate)
    }
}
