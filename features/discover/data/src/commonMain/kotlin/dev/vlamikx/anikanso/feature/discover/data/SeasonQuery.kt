// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.discover.data

import com.apollographql.apollo.api.Optional
import dev.vlamikx.anikanso.feature.discover.data.graphql.ChartPageQuery
import dev.vlamikx.anikanso.core.network.graphql.type.MediaFormat as ApiMediaFormat
import dev.vlamikx.anikanso.core.network.graphql.type.MediaSeason as ApiMediaSeason
import dev.vlamikx.anikanso.core.network.graphql.type.MediaType as ApiMediaType

internal fun SeasonList.query(page: Int, showAdult: Boolean) = ChartPageQuery(
    page = page,
    type = ApiMediaType.ANIME,
    sort = listOf(order.toApi()),
    // The names of `core:model`'s enums are AniList's own.
    season = Optional.present(ApiMediaSeason.valueOf(season.season.name)),
    seasonYear = Optional.present(season.year),
    formats = Optional.present(formats.map { ApiMediaFormat.valueOf(it.name) }),
    isAdult = adultFilter(showAdult),
)
