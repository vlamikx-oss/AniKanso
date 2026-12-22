// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.model

/** What a [PersonCard] stands for. AniList's ids overlap between the kinds, so a kind and an id identify a card. */
enum class PersonKind { CHARACTER, STAFF, STUDIO }

/**
 * A character, a staff member or a studio as a list shows it. Every request that returns one fills the same fields.
 * A studio holds its name alone, in [PersonName.full], and has no [image].
 */
data class PersonCard(val kind: PersonKind, val id: Int, val name: PersonName, val image: PersonImage? = null)

/** The URLs of a portrait: [medium] is 100 px wide, [large] 230 px. */
data class PersonImage(val medium: String?, val large: String?)

/** The name a screen shows for this card: a studio's own, or the person's [shownIn] the Viewer's name [language]. */
fun PersonCard.nameIn(language: StaffNameLanguage?): String =
    if (kind == PersonKind.STUDIO) name.full.orEmpty() else name.shownIn(language)
