// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.sample

import dev.vlamikx.anikanso.core.model.MediaFormat
import dev.vlamikx.anikanso.core.model.MediaFormat.MOVIE
import dev.vlamikx.anikanso.core.model.MediaFormat.ONA
import dev.vlamikx.anikanso.core.model.MediaFormat.OVA
import dev.vlamikx.anikanso.core.model.MediaFormat.TV
import dev.vlamikx.anikanso.core.model.MediaFormat.TV_SHORT

/** An invented title, before `SampleData` gives it an id, dates and numbers. [genres] are AniList's, comma-separated. */
internal class SampleTitle(
    val romaji: String,
    val english: String?,
    val native: String,
    val genres: String,
    val format: MediaFormat = TV,
    /** An anime's episodes or a finished manga's chapters. Null is unknown. */
    val length: Int? = 12,
    val volumes: Int? = null,
    val isAdult: Boolean = false,
) {
    val genreNames: List<String> get() = genres.split(", ")
}

/** The anime of the current Season, all airing. The first ones air today (`SampleData`). */
internal val AiringAnime = listOf(
    SampleTitle("Shiomachi no Tourou", "Lanterns of the Tide Town", "潮街の灯籠", "Fantasy, Drama"),
    SampleTitle("Yakan Yuubinkyoku", "The Night Post Office", "夜間郵便局", "Mystery, Supernatural"),
    SampleTitle("Kumo no Ue no Panya", "The Bakery Above the Clouds", "雲の上のパン屋", "Comedy, Slice of Life"),
    SampleTitle("Tetsu no Hibari", "Iron Skylark", "鉄のヒバリ", "Action, Mecha", length = 24),
    SampleTitle("Hokori to Hoshi", "Dust and Stars", "埃と星", "Adventure, Sci-Fi", length = 13),
    SampleTitle("Saigo no Kippu", "The Last Ticket", "最後の切符", "Drama, Mystery"),
    SampleTitle("Nemuri Hebi no Mori", "Forest of the Sleeping Serpent", "眠り蛇の森", "Fantasy, Horror"),
    SampleTitle("Oretachi no Curling", "Sweep!", "俺たちのカーリング", "Comedy, Sports", length = 13),
    SampleTitle("Garasu no Kujira", "The Glass Whale", "硝子の鯨", "Drama, Fantasy"),
    SampleTitle("Kinyoubi no Renkinjutsushi", "Friday's Alchemist", "金曜日の錬金術師", "Comedy, Fantasy"),
    SampleTitle("Zeroban Hoomu", "Platform Zero", "零番ホーム", "Psychological, Thriller"),
    SampleTitle("Amayadori Quartet", null, "雨宿りカルテット", "Music, Slice of Life"),
    SampleTitle("Kaizoku Kanteishi", "The Pirate Appraiser", "海賊鑑定士", "Action, Adventure", length = 24),
    SampleTitle("Tsuki no Ura no Gakkou", "School on the Far Side", "月の裏の学校", "Comedy, Sci-Fi"),
    SampleTitle("Hidamari Chuudoku", "Sunspot Addict", "ひだまり中毒", "Comedy, Slice of Life", TV_SHORT),
    SampleTitle("Kagami Ryokan", "The Mirror Inn", "鏡旅館", "Horror, Supernatural"),
    SampleTitle("Neko to Sokuryoushi", "The Cat and the Surveyor", "猫と測量士", "Adventure, Slice of Life", ONA),
    SampleTitle("Doyou no Majin", "The Saturday Genie", "土曜の魔神", "Comedy, Supernatural", length = null),
)

/** The anime of the next Season, none of them out yet. */
internal val UpcomingAnime = listOf(
    SampleTitle("Yuki Doke Radio", "Snowmelt Radio", "雪解けラジオ", "Drama, Music"),
    SampleTitle("Mukashi Robotto Datta", "I Used to Be a Robot", "昔ロボットだった", "Comedy, Sci-Fi", length = null),
    SampleTitle("Umi e Kaeru Densha", "The Train Back to the Sea", "海へ帰る電車", "Drama, Supernatural"),
    SampleTitle("Sanbiki no Bannin", "Three Little Wardens", "三匹の番人", "Adventure, Fantasy", length = 24),
    SampleTitle("Kemuri no Oukoku", "Kingdom of Smoke", "煙の王国", "Action, Fantasy", length = null),
    SampleTitle("Hoshi Hiroi no Yoru", "The Star Pickers' Night", "星拾いの夜", "Fantasy, Romance"),
    SampleTitle("Rakugaki Kishidan", "The Doodle Knights", "落書き騎士団", "Action, Comedy"),
    SampleTitle("Shizuka na Kaminari", "Quiet Thunder", "静かな雷", "Drama, Sports", length = 13),
    SampleTitle("Mitsuba Tanteisha", "Trefoil Detectives", "三つ葉探偵社", "Mystery"),
    SampleTitle("Tabi Suru Honbako", "The Travelling Bookcase", "旅する本箱", "Adventure, Slice of Life"),
    SampleTitle("Gogo Sanji no Ryuu", "The Three O'Clock Dragon", "午後三時の竜", "Comedy, Fantasy", length = null),
    SampleTitle("Aoi Hone", "Blue Bones", "青い骨", "Horror, Mystery"),
    SampleTitle("Toumei na Orchestra", "The Invisible Orchestra", "透明なオーケストラ", "Drama, Music"),
    SampleTitle("Kikyuu Yatai", null, "気球屋台", "Comedy, Slice of Life", TV_SHORT),
    SampleTitle("Owaranai Houkago Kikai", "The Endless After-School Engine", "終わらない放課後機械", "Sci-Fi, Thriller"),
    SampleTitle("Fuyu no Kujaku", "Winter Peacock", "冬の孔雀", "Drama, Romance", MOVIE, length = 1),
)

/** Anime of earlier years, all finished. `SampleData` puts most of them in the sample Library, in this order. */
internal val FinishedAnime = listOf(
    SampleTitle(
        "Uchi no Furui Toudai ga Totsuzen Shaberi Dashita node, Shikata naku Ryoushi wo Yamete Tabi ni Deru Koto ni " +
            "Shita Ken ni Tsuite no Nagai Nagai Houkokusho",
        "The Long, Long Report on How Our Old Lighthouse Suddenly Began to Talk, So I Had No Choice but to Quit " +
            "Fishing and Set Out on a Journey with It",
        "うちの古い灯台が突然しゃべり出したので、仕方なく漁師をやめて旅に出ることにした件についての長い長い報告書",
        "Adventure, Comedy",
    ),
    SampleTitle("Akatsuki no Hatago", "The Daybreak Inn", "暁の旅籠", "Fantasy, Slice of Life", length = 24),
    SampleTitle("Sabita Tsubasa", "Rusted Wings", "錆びた翼", "Action, Mecha", length = 25),
    SampleTitle("Mayonaka no Shokutaku", "The Midnight Table", "真夜中の食卓", "Slice of Life"),
    SampleTitle("Kitsune no Shorui", "Fox Paperwork", "狐の書類", "Comedy, Supernatural"),
    SampleTitle("Hashi no Shita no Uchuu", "The Universe Under the Bridge", "橋の下の宇宙", "Drama, Sci-Fi", length = 13),
    SampleTitle("Tooboe Shoukai", "Howl & Company", "遠吠え商会", "Action, Comedy", length = 26),
    SampleTitle("Shio to Hai", "Salt and Ash", "塩と灰", "Drama, Thriller"),
    SampleTitle("Kaze Machi Kouro", "Waiting for Wind", "風待ち航路", "Adventure, Drama", length = 24),
    SampleTitle("Chiisana Shihoushoshi", "The Little Notary", "小さな司法書士", "Comedy, Slice of Life"),
    SampleTitle("Yoru wo Nuu Hito", "The One Who Sews the Night", "夜を縫う人", "Fantasy, Mystery"),
    SampleTitle("Denpatou no Majo", "The Radio Tower Witch", "電波塔の魔女", "Fantasy, Sci-Fi", length = 13),
    SampleTitle("Ichigatsu no Semi", "January Cicadas", "一月の蝉", "Drama, Romance"),
    SampleTitle("Gekitou! Origami Bu", "Fold or Fall", "激闘!折り紙部", "Comedy, Sports", length = 24),
    SampleTitle("Kareha no Tsuushin", "Letters from Dry Leaves", "枯葉の通信", "Drama, Mystery"),
    SampleTitle("Suichuu Toshokan", "The Underwater Library", "水中図書館", "Fantasy, Mystery", length = 11),
    SampleTitle("Nana-iro no Kagi", "The Seven-Coloured Key", "七色の鍵", "Adventure, Mahou Shoujo", length = 50),
    SampleTitle("Saihate Garage", "Garage at the World's End", "最果てガレージ", "Sci-Fi, Slice of Life"),
    SampleTitle("Tenbin no Kenshi", "Swordsman of the Scales", "天秤の剣士", "Action, Drama", length = 26),
    SampleTitle("Kobune to Kyojin", "The Skiff and the Giant", "小舟と巨人", "Adventure, Fantasy", MOVIE, length = 1),
    SampleTitle("Usotsuki no Tenki Yohou", "A Liar's Forecast", "嘘つきの天気予報", "Comedy, Romance"),
    SampleTitle("Mokusei Hoteru", "Hotel Jupiter", "木星ホテル", "Mystery, Sci-Fi", length = 13),
    SampleTitle("Hari no Nai Tokei", "A Clock Without Hands", "針のない時計", "Psychological, Thriller"),
    SampleTitle("Yagi ga Mita Yume", "What the Goat Dreamed", "山羊が見た夢", "Comedy, Fantasy", ONA, length = 8),
    SampleTitle("Kouya no Piano Chouritsushi", "The Wasteland Piano Tuner", "荒野のピアノ調律師", "Drama, Music"),
    SampleTitle("Ryuusei Untensha", "Meteor Driver", "流星運転者", "Action, Sports", length = 24),
    SampleTitle("Haiiro no Hanabi", "Grey Fireworks", "灰色の花火", "Drama, Psychological"),
    SampleTitle("Tonari no Kaitei Jin", "The Seafloor People Next Door", "隣の海底人", "Comedy, Sci-Fi"),
    SampleTitle("Shiroi Meiro", "White Labyrinth", "白い迷路", "Horror, Psychological", length = 11),
    SampleTitle("Kin no Haguruma", "The Golden Cogwheel", "金の歯車", "Adventure, Mecha", length = 39),
    SampleTitle("Asagiri Suisha", "Morning Mist Mill", "朝霧水車", "Romance, Slice of Life"),
    SampleTitle("Bouken wa Raishuu Kara", "Adventure Starts Next Week", "冒険は来週から", "Adventure, Comedy"),
    SampleTitle("Koori no Shokunin", "The Ice Artisan", "氷の職人", "Drama, Slice of Life"),
    SampleTitle("Yoichi no Ohimesama", "Princess of the Night Market", "夜市のお姫様", "Action, Romance", length = 13),
    SampleTitle("Kaminari Zaka", "Thunder Slope", "雷坂", "Drama, Sports", length = 25),
    SampleTitle("Hoshizora Kouji Chuu", "Night Sky Under Construction", "星空工事中", "Comedy, Sci-Fi"),
    SampleTitle("Wasuremono no Shima", "The Island of Lost Things", "忘れ物の島", "Adventure, Supernatural"),
    SampleTitle("Tegami no Nai Haitatsunin", "The Courier with No Letters", "手紙のない配達人", "Drama, Mystery", length = 13),
    SampleTitle("Kuroi Mizuumi", "The Black Lake", "黒い湖", "Horror, Thriller", OVA, length = 4),
    SampleTitle("Ohiru no Yuusha", "The Lunchtime Hero", "お昼の勇者", "Comedy, Fantasy", TV_SHORT),
    SampleTitle("Sora Tobu Sentouya", "The Flying Bathhouse", "空飛ぶ銭湯屋", "Comedy, Fantasy"),
    SampleTitle("Tsuioku no Senro", "Tracks of Remembrance", "追憶の線路", "Drama, Romance", length = 24),
    SampleTitle("Kumagaya-ke no Uchuusen", "The Kumagaya Family Spaceship", "熊谷家の宇宙船", "Comedy, Sci-Fi"),
    SampleTitle("Mori no Saibankan", "The Forest Judge", "森の裁判官", "Fantasy, Mystery"),
    SampleTitle("Souko no Zankyou", "Warehouse Reverb", "倉庫の残響", "Drama, Music", length = 13),
    SampleTitle("Yonaka no Relay", "Midnight Relay", "夜中のリレー", "Sports, Supernatural"),
    SampleTitle("Tane wo Maku Heishi", "The Soldier Who Sowed Seeds", "種をまく兵士", "Action, Drama", length = 24),
    SampleTitle("Kaidan Kissa Yanagi", "Cafe Willow Ghost Stories", "怪談喫茶柳", "Horror, Slice of Life"),
    SampleTitle("Sango no Tou", "The Coral Tower", "珊瑚の塔", "Adventure, Fantasy", length = 24),
    SampleTitle("Aki no Kousaten", "Autumn Crossing", "秋の交差点", "Drama, Romance", MOVIE, length = 1),
    SampleTitle("Jishaku Shoujo Poppo", "Magnet Girl Poppo", "磁石少女ポッポ", "Comedy, Mahou Shoujo", length = 51),
    SampleTitle("Seijaku no Kishu", "The Silent Rider", "静寂の騎手", "Action, Sci-Fi"),
    SampleTitle("Yane no Ue no Kagakusha", "The Rooftop Chemist", "屋根の上の化学者", "Comedy, Mystery"),
    SampleTitle("Tsubame Kou no Natsu", "Summer in Swallow Harbour", "燕港の夏", "Romance, Slice of Life"),
    SampleTitle("Kage Fumi Kyousoukyoku", "Shadow Tag Concerto", "影踏み協奏曲", "Music, Supernatural", length = 13),
    SampleTitle("Tetsudou Ookami", "The Railway Wolf", "鉄道狼", "Action, Adventure", length = 26),
    SampleTitle(
        "Mizu ga Oboete Iru Koto",
        "What the Water Remembers",
        "水が覚えていること",
        "Drama, Fantasy",
        MOVIE,
        length = 1,
    ),
    SampleTitle("Beniiro no Heya", "The Crimson Room", "紅色の部屋", "Drama, Romance", OVA, length = 2, isAdult = true),
    SampleTitle("Shinkai Marathon", "Deep Sea Marathon", "深海マラソン", "Comedy, Sports"),
    SampleTitle("Mugi no Senkan", "Battleship Barley", "麦の戦艦", "Action, Mecha", length = 50),
    SampleTitle("Yuurei Fudousan", "Phantom Realty", "幽霊不動産", "Comedy, Supernatural"),
    SampleTitle("Kiri no Naka no Senaka", "A Back in the Fog", "霧の中の背中", "Mystery, Thriller"),
    SampleTitle("Tokei Uo", "Clockfish", "時計魚", "Psychological, Sci-Fi", length = 11),
    SampleTitle("Ringo Boushi Ressha", "The Apple Hat Express", "林檎帽子列車", "Adventure, Comedy", length = 24),
    SampleTitle("Sayonara Hoshimikan", "Goodbye, Stargazers' Hall", "さよなら星見館", "Drama, Slice of Life"),
    SampleTitle("Suna no Orugoru", "The Music Box of Sand", "砂のオルゴール", "Adventure, Music"),
    SampleTitle("Maigo no Kaminari-sama", "The Lost Thunder God", "迷子の雷様", "Comedy, Supernatural"),
    SampleTitle("Roku-gatsu no Yukidaruma", "Snowman in June", "六月の雪だるま", "Fantasy, Romance"),
    SampleTitle("Hagane no Shokki", "Tableware of Steel", "鋼の食器", "Action, Comedy", ONA, length = 6),
    SampleTitle("Toumorokoshi Wakusei", "Planet Corn", "とうもろこし惑星", "Comedy, Sci-Fi"),
)
