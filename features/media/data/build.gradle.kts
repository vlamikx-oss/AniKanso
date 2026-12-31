// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

plugins {
    id("anikanso.feature.data")
    // The Feature's GraphQL operations: AniList's in src/commonMain/graphql, and AnimeThemes.moe's in
    // src/commonMain/graphql-animethemes.
    id("anikanso.apollo.animethemes")
}
