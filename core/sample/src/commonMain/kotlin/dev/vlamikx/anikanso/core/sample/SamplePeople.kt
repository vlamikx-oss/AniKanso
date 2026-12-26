// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.sample

import dev.vlamikx.anikanso.core.model.PersonName

private val NamedCharacters = listOf(
    personName("Minato", "Shiosaki", "潮崎 湊"),
    personName("Tomoshi", "Akarigi", "灯木 ともし"),
    personName("Yoruko", "Kitte", "切手 夜子"),
    personName("Bernd", "Brotmann", "ベルント・ブロートマン"),
    personName("Hibari", "Kurogane", "黒鉄 ひばり"),
    personName("Elsie", "Farrow", native = null, middle = "Maude"),
    personName("Sena", "Hokorida", "埃田 セナ"),
    personName("Orochi", null, "オロチ"),
    personName("Kazuha", "Kiritani", "切谷 一葉"),
    personName("Dorothea", "Vint", "ドロテア・ヴィント"),
    personName("Taiga", "Ishikuro", "石黒 タイガ"),
    personName("Poppo", null, "ポッポ"),
    personName("Reiji", "Kagamiya", "鏡屋 零士"),
    personName("Mugi", "Funabashira", "船柱 麦"),
    PersonName(native = "名無しの灯台"),
    personName("Hana", "Amayado", "雨宿 花"),
    personName("Gorou", "Sokuryou", "測量 五郎"),
    personName("Seo-ah", "Yurim", "유림 서아"),
    personName("Do-gyeom", "Mun", "문 도겸"),
    personName("Isolde", "Quillfeather", "イゾルデ・クイルフェザー"),
    personName("Natsu", "Tsubamezaki", "燕崎 夏"),
    personName("Ringo", null, "リンゴ"),
    personName("Captain", "Barley", "バーレイ船長"),
    personName("Shizuku", "Mizukaki", "水垣 雫"),
)

private val CrowdFamilies = listOf(
    "Hamabe" to "浜辺",
    "Kasumi" to "霞",
    "Tobari" to "帳",
    "Minazuki" to "水無月",
    "Sagiri" to "狭霧",
    "Unohara" to "卯原",
)

private val CrowdGivenNames = listOf(
    "Aoi" to "葵",
    "Ren" to "蓮",
    "Yuzu" to "柚",
    "Kohaku" to "琥珀",
    "Itsuki" to "樹",
    "Mio" to "澪",
)

/**
 * The characters. Among them are one with a middle name, some with a single name, one with no native name and one with
 * a native name alone, because each reads differently in the Viewer's name language. After them comes a crowd, so
 * that a title can have more than one page of them.
 */
internal val CharacterNames: List<PersonName> = NamedCharacters + CrowdGivenNames.flatMap { (first, nativeFirst) ->
    CrowdFamilies.map { (last, nativeLast) -> personName(first, last, "$nativeLast $nativeFirst") }
}

/** The staff, voice actors included. */
internal val StaffNames = listOf(
    personName("Harumichi", "Tokunoe", "徳ノ江 晴道"),
    personName("Sayo", "Minakuchi", "皆口 紗世"),
    personName("Kenzou", "Araragata", "荒々形 謙三"),
    personName("Yui", "Hoshimachida", "星町田 ゆい"),
    personName("Toma", "Kuzuryuin", "九頭竜院 斗真"),
    personName("Marit", "Solbakke", native = null),
    personName("Akane", "Todorokawa", "轟川 茜"),
    personName("Jun-seo", "Baekrim", "백림 준서"),
    personName("Rokuro", "Nagatsuki", "長月 六朗"),
    personName("Chihiro", "Umenokoji", "梅小路 千尋"),
    personName("Eleanor", "Thwaite", native = null, middle = "June"),
    personName("Daigo", "Senzakiya", "千崎屋 大悟"),
    personName("Mio", "Kagerouda", "陽炎田 澪"),
    personName("Souichi", "Yaguruma", "矢車 壮一"),
    personName("Nagimaru", null, "凪丸"),
    personName("Hisako", "Tachibanagi", "立花木 久子"),
)

/** The animation studios. */
internal val StudioNames = listOf(
    "Studio Paperlantern",
    "Kawauso Works",
    "Northlight Animation",
    "Tetrapod Pictures",
    "Atelier Sunagawa",
    "Seven Umbrellas",
    "Halfmoon Factory",
    "Studio Yanagi & Co.",
).map { PersonName(full = it) }

/** AniList writes the full name with the given name first. */
private fun personName(first: String, last: String?, native: String?, middle: String? = null) = PersonName(
    first = first,
    middle = middle,
    last = last,
    full = listOfNotNull(first, middle, last).joinToString(" "),
    native = native,
)
