// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.media.presentation

import dev.vlamikx.anikanso.core.model.CharacterRole
import dev.vlamikx.anikanso.core.model.MediaRelation
import dev.vlamikx.anikanso.feature.media.domain.MediaListKind
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.Res
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.characters
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.recommendations
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.relation_adaptation
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.relation_alternative
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.relation_character
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.relation_compilation
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.relation_contains
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.relation_other
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.relation_parent
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.relation_prequel
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.relation_sequel
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.relation_side_story
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.relation_source
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.relation_spin_off
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.relation_summary
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.relations
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.role_background
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.role_main
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.role_supporting
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.staff
import org.jetbrains.compose.resources.StringResource

/** What the section and the whole list are called. */
internal val MediaListKind.title: StringResource
    get() = when (this) {
        MediaListKind.CHARACTERS -> Res.string.characters
        MediaListKind.STAFF -> Res.string.staff
        MediaListKind.RELATIONS -> Res.string.relations
        MediaListKind.RECOMMENDATIONS -> Res.string.recommendations
    }

internal val CharacterRole.label: StringResource
    get() = when (this) {
        CharacterRole.MAIN -> Res.string.role_main
        CharacterRole.SUPPORTING -> Res.string.role_supporting
        CharacterRole.BACKGROUND -> Res.string.role_background
    }

internal val MediaRelation.label: StringResource
    get() = when (this) {
        MediaRelation.SOURCE -> Res.string.relation_source
        MediaRelation.ADAPTATION -> Res.string.relation_adaptation
        MediaRelation.PREQUEL -> Res.string.relation_prequel
        MediaRelation.SEQUEL -> Res.string.relation_sequel
        MediaRelation.PARENT -> Res.string.relation_parent
        MediaRelation.SIDE_STORY -> Res.string.relation_side_story
        MediaRelation.SPIN_OFF -> Res.string.relation_spin_off
        MediaRelation.ALTERNATIVE -> Res.string.relation_alternative
        MediaRelation.SUMMARY -> Res.string.relation_summary
        MediaRelation.COMPILATION -> Res.string.relation_compilation
        MediaRelation.CONTAINS -> Res.string.relation_contains
        MediaRelation.CHARACTER -> Res.string.relation_character
        MediaRelation.OTHER -> Res.string.relation_other
    }
