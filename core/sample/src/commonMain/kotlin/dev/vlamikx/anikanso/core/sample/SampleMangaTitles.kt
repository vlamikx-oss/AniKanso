// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.sample

import dev.vlamikx.anikanso.core.model.MediaFormat.MANGA
import dev.vlamikx.anikanso.core.model.MediaFormat.NOVEL
import dev.vlamikx.anikanso.core.model.MediaFormat.ONE_SHOT

/** Manga from Japan, light novels and a one-shot included. A [length][SampleTitle.length] of null is still running. */
internal val JapaneseManga = listOf(
    SampleTitle("Mado no Mukou no Gunka", "Marching Song Beyond the Window", "窓の向こうの軍歌", "Drama", MANGA, null),
    SampleTitle("Kawauso Shokudou", "The Otter Diner", "川獺食堂", "Comedy, Slice of Life", MANGA, null),
    SampleTitle("Ougon Suidou", "The Golden Aqueduct", "黄金水道", "Action, Adventure", MANGA, length = 148, volumes = 17),
    SampleTitle(
        "Tensei Shitara Mizuoke Datta Ore no Shizuka na Kaji",
        "Reborn as a Smithy's Water Bucket",
        "転生したら水桶だった俺の静かな鍛冶",
        "Comedy, Fantasy",
        NOVEL,
        length = null,
    ),
    SampleTitle("Shinya no Hyouhon", "Midnight Specimens", "深夜の標本", "Horror, Mystery", MANGA, length = 62, volumes = 8),
    SampleTitle("Tanpopo Butai", "Dandelion Platoon", "蒲公英部隊", "Action, Drama", MANGA, null),
    SampleTitle(
        "Kasa no Nai Machi",
        "A Town Without Umbrellas",
        "傘のない町",
        "Drama, Romance",
        MANGA,
        length = 40,
        volumes = 5,
    ),
    SampleTitle("Boku no Rinjin wa Kazan", "My Neighbour the Volcano", "僕の隣人は火山", "Comedy", MANGA, null),
    SampleTitle(
        "Hotaru Keisan",
        "Firefly Arithmetic",
        "蛍計算",
        "Romance, Slice of Life",
        MANGA,
        length = 71,
        volumes = 9,
    ),
    SampleTitle("Gin no Hashigo", "The Silver Ladder", "銀の梯子", "Adventure, Fantasy", MANGA, null),
    SampleTitle("Ato Ippun", "One More Minute", "あと一分", "Drama, Sci-Fi", ONE_SHOT, length = 1),
    SampleTitle(
        "Kaki no Ki Saiban",
        "The Persimmon Trial",
        "柿の木裁判",
        "Comedy, Mystery",
        MANGA,
        length = 33,
        volumes = 4,
    ),
    SampleTitle("Oboro Kaidou", "The Hazy Highway", "朧街道", "Horror, Supernatural", MANGA, null),
    SampleTitle("Mahou Shiken Kanningu", "Cheating on the Magic Exam", "魔法試験カンニング", "Comedy, Fantasy", NOVEL, null),
    SampleTitle("Yuuhi wo Uru Mise", "The Shop That Sells Sunsets", "夕日を売る店", "Fantasy, Slice of Life", MANGA, null),
    SampleTitle(
        "Ippon Ashi no Taishou",
        "The One-Legged General",
        "一本足の大将",
        "Action",
        MANGA,
        length = 210,
        volumes = 24,
    ),
    SampleTitle("Nagai Rouka", null, "長い廊下", "Psychological, Thriller", MANGA, length = 27, volumes = 3),
    SampleTitle("Kujira no Kitchin", "The Whale's Kitchenette", "鯨のキッチン", "Comedy, Slice of Life", MANGA, null),
    SampleTitle("Hyakunen Ame", "Hundred-Year Rain", "百年雨", "Drama, Fantasy", NOVEL, length = 96, volumes = 11),
    SampleTitle("Sofubo no Uchuu Ryokou", "Grandparents in Orbit", "祖父母の宇宙旅行", "Comedy, Sci-Fi", MANGA, null),
)

/** Manga from South Korea, for Discover's manhwa row. */
internal val KoreanManga = listOf(
    SampleTitle("Yuriseong-ui Munjigi", "Gatekeeper of the Glass Castle", "유리성의 문지기", "Action, Fantasy", MANGA, null),
    SampleTitle(
        "Saebyeok Sijang Saramdeul",
        "People of the Dawn Market",
        "새벽 시장 사람들",
        "Drama, Slice of Life",
        MANGA,
        null,
    ),
    SampleTitle("Geurimja Eunhaeng", "The Shadow Bank", "그림자 은행", "Mystery, Thriller", MANGA, length = 88),
    SampleTitle("Badaui Jaebongsa", "Tailor of the Sea", "바다의 재봉사", "Fantasy, Romance", MANGA, null),
    SampleTitle("Isibi Cheung Jeongwon", "The Garden on Floor 22", "이십이 층 정원", "Slice of Life", MANGA, length = 54),
    SampleTitle("Cheondung Baedal", "Thunder Delivery", "천둥 배달", "Action, Comedy", MANGA, null),
    SampleTitle("Jongi Wanggukui Banran", "Revolt of the Paper Kingdom", "종이 왕국의 반란", "Action, Drama", MANGA, null),
    SampleTitle("Neoguri Tamjeong", "Detective Raccoon Dog", "너구리 탐정", "Comedy, Mystery", MANGA, length = 120),
    SampleTitle("Dalbit Suseonso", "Moonlight Repairs", "달빛 수선소", "Drama, Supernatural", MANGA, null),
    SampleTitle("Majimak Deungsan", "The Final Ascent", "마지막 등산", "Drama, Sports", MANGA, length = 45),
    SampleTitle("Goyangi Hangongsa", "Cat Airlines", "고양이 항공사", "Comedy", MANGA, null),
    SampleTitle("Eoreum Gisaui Pyeonji", "Letters of the Ice Knight", "얼음 기사의 편지", "Fantasy, Romance", MANGA, null),
    SampleTitle("Oraedoen Radio", "The Old Radio", "오래된 라디오", "Psychological, Supernatural", MANGA, length = 60),
    SampleTitle("Yeonghon Setakso", "Soul Laundry", "영혼 세탁소", "Slice of Life, Supernatural", MANGA, null),
    SampleTitle("Byeoljari Gonghakja", "The Constellation Engineer", "별자리 공학자", "Romance, Sci-Fi", MANGA, null),
    SampleTitle("Moraepanui Wang", "King of the Sand Arena", "모래판의 왕", "Action, Sports", MANGA, length = 77),
)
