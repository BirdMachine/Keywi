package com.dessalines.thumbkey.ui.components.keyboard

/**
 * Built-in whole-string palette for the Kaomoji room.
 *
 * Keep the data model generic: the same category/item shape can later back user snippets,
 * decorative Unicode palettes, ASCII-art fragments, or a remote EmojiCombos provider.
 */
data class StringPaletteItem(
    val text: String,
    val label: String? = null,
    val alternates: List<String> = emptyList(),
    val tags: Set<String> = emptySet(),
)

data class StringPaletteCategory(
    val id: String,
    val title: String,
    val glyph: String,
    val items: List<StringPaletteItem>,
)

object KaomojiLibrary {
    /** Additional release presets, kept separate so saved collections can receive only new items. */
    internal val expansion: Map<String, List<StringPaletteItem>> =
        mapOf(
            "happy" to
                listOf(
                    item("(^_^)", "smile", "happy"),
                    item("(≧▽≦)", "laugh", "excited"),
                    item("(*´▽`*)", "delight", "smile"),
                    item("ヽ(◕‿◕)ノ", "welcome", "wave"),
                    item("(๑˃̵ᴗ˂̵)و", "yay", "victory"),
                    item("(｡◕‿◕｡)", "happy", "cute"),
                    item("(⌒‿⌒)", "grin", "calm"),
                    item("ヽ(*⌒▽⌒*)ﾉ", "celebration", "hooray"),
                    item("☆(≧ω≦)☆", "sparkle", "excited"),
                    item("٩(ˊᗜˋ*)و", "cheer", "yay"),
                ),
            "affection" to
                listOf(
                    item("( ´ ▽ ` )♡", "affection", "heart"),
                    item("(≧◡≦) ♡", "love", "cute"),
                    item("(づ◕ᴗ◕)づ", "hug", "comfort"),
                    item("( ˶ˆᗜˆ˵ )", "blush", "cute"),
                    item("(｡♥‿♥｡)", "heart eyes", "love"),
                    item("♡(˶˘ ³˘˶)", "kiss", "blush"),
                    item("(つ´ω`)つ", "hug", "support"),
                    item("(人´∀`)♡", "thanks", "love"),
                    item("♡(｡- ω -｡)", "fond", "sleepy"),
                    item("( ˘͈ ᵕ ˘͈ ♡)", "adoration", "soft"),
                ),
            "smug" to
                listOf(
                    item(">:3", "mischief", "smug"),
                    item(":3", "cat smile", "cute"),
                    item("(¬_¬ )", "side-eye", "skeptical"),
                    item("(￣ー￣)", "smirk", "calm"),
                    item("( •̀ ω •́ )✧", "proud", "sparkle"),
                    item("(ツ)", "casual", "smile"),
                    item("( ･ิω･ิ)", "smug", "mischief"),
                    item("(-‿◦)", "wink", "smirk"),
                    item("(￣^￣)ゞ", "salute", "proud"),
                    item("(¬ᴗ¬)", "scheming", "mischief"),
                ),
            "chaos" to
                listOf(
                    item("（ノ°□°）ノ", "panic", "chaos"),
                    item("ヽ(°〇°)ﾉ", "alarm", "surprise"),
                    item("┻━┻ ︵ ＼(°□°)/", "flip", "table"),
                    item("ε=ε=┌( >_<)┘", "run", "escape"),
                    item("(((o(*°▽°*)o)))", "hyper", "excited"),
                    item("(ﾉ｀□´)ﾉ⌒┫", "throw", "chaos"),
                    item("ヽ(°◇° ; )ﾉ", "panic", "confusion"),
                    item("／(≧口≦)＼", "scream", "chaos"),
                    item("⌐■_■", "cool", "glasses"),
                    item("(ง •̀_•́)ง", "ready", "fight"),
                ),
            "sad" to
                listOf(
                    item("Q_Q", "cry", "sad"),
                    item("(T_T)", "cry", "tears"),
                    item("(；ω；)", "sad", "cry"),
                    item("(｡•́ - •̀｡)", "pout", "sad"),
                    item("(╯︵╰,)", "downcast", "sad"),
                    item("(つ﹏⊂)", "hide", "cry"),
                    item("（；へ：）", "tears", "sad"),
                    item("(´；д；`)", "sobbing", "cry"),
                    item("( •́ ᴖ •̀ )", "sad", "pout"),
                    item("(｡•́︿•̀｡)♡", "comfort", "sad"),
                ),
            "angry" to
                listOf(
                    item("(-_-#)", "annoyed", "anger"),
                    item("(｀Д´)", "shout", "angry"),
                    item("( `ε´ )", "pout", "angry"),
                    item("٩(๑`^´๑)۶", "furious", "rage"),
                    item("(งಠ_ಠ)ง", "ready", "fight"),
                    item("( •̀へ•́ )", "determined", "angry"),
                    item("(¬､¬)", "irritated", "side-eye"),
                    item("＼(｀ロ´)／", "yelling", "angry"),
                    item("(╬ Ò﹏Ó)", "rage", "frustrated"),
                    item("(￣ε￣＃)", "annoyed", "pout"),
                ),
            "animals" to
                listOf(
                    item("(•ө•)", "bird", "birb"),
                    item("₍ᐢ. ̫.ᐢ₎", "rabbit", "bunny"),
                    item("(=｀ω´=)", "cat", "grumpy"),
                    item("ʕง•ᴥ•ʔง", "bear", "fight"),
                    item("꒰ᐢ. .ᐢ꒱", "bunny", "cute"),
                    item("ᕦ(•ө•)ᕤ", "bird", "strong"),
                    item("(•ө•)ﾉ", "bird", "wave"),
                    item("(=ↀωↀ=)", "cat", "wide eyes"),
                    item("U´ᴥ`U", "dog", "happy"),
                    item("(°ө°)", "bird", "surprised"),
                ),
            "shrug" to
                listOf(
                    item("._.", "blank", "awkward"),
                    item("(・_・)", "neutral", "react"),
                    item("(・・;)", "sweat", "awkward"),
                    item("(・・?)", "question", "confused"),
                    item("(⊙口⊙)", "shock", "surprise"),
                    item("(－_－) zzZ", "sleepy", "tired"),
                    item("(￣o￣) . z Z", "yawn", "sleepy"),
                    item("m(_ _)m", "bow", "sorry"),
                    item("(人´ω`)", "please", "thanks"),
                    item("(・ω・ )", "curious", "ponder"),
                ),
        )

    val categories: List<StringPaletteCategory> =
        listOf(
            StringPaletteCategory(
                id = "happy",
                title = "Happy",
                glyph = "(＾▽＾)",
                items =
                    listOf(
                        item("(＾▽＾)", "happy", "smile"),
                        item("(｡•̀ᴗ-)✧", "wink", "sparkle"),
                        item("(ﾉ◕ヮ◕)ﾉ*:･ﾟ✧", "celebrate", "sparkle"),
                        item("ヽ(・∀・)ﾉ", "yay", "wave"),
                        item("٩(◕‿◕｡)۶", "excited", "yay"),
                        item("(✿◠‿◠)", "sweet", "flower"),
                    ),
            ),
            StringPaletteCategory(
                id = "affection",
                title = "Affection",
                glyph = "♡",
                items =
                    listOf(
                        item("(づ｡◕‿‿◕｡)づ", "hug", "love"),
                        item("(っ˘з(˘⌣˘ )", "kiss", "love"),
                        item("♡( ◡‿◡ )", "love", "soft"),
                        item("( ˘ ³˘)♥", "kiss", "heart"),
                        item("(づ￣ ³￣)づ", "hug", "kiss"),
                    ),
            ),
            StringPaletteCategory(
                id = "smug",
                title = "Smug",
                glyph = "(¬‿¬)",
                items =
                    listOf(
                        item("(¬‿¬)", "smug", "side-eye"),
                        item("(￣ω￣)", "smug", "calm"),
                        item("( ͡° ͜ʖ ͡°)", "lenny", "mischief"),
                        item("(￣▽￣)ノ", "casual", "wave"),
                        item("( •̀ᴗ•́ )و", "confident", "determined"),
                    ),
            ),
            StringPaletteCategory(
                id = "chaos",
                title = "Chaos",
                glyph = "╯︵┻━┻",
                items =
                    listOf(
                        item("(╯°□°）╯︵ ┻━┻", "table flip", "rage"),
                        item("┬─┬ノ( º _ ºノ)", "table restore", "calm"),
                        item("┻━┻ ︵ヽ(`Д´)ﾉ︵ ┻━┻", "double flip", "rage"),
                        item("ヘ(°◇、°)ノ", "derp", "chaos"),
                        item("༼ つ ◕_◕ ༽つ", "summon", "give"),
                    ),
            ),
            StringPaletteCategory(
                id = "sad",
                title = "Sad",
                glyph = "(╥﹏╥)",
                items =
                    listOf(
                        item("(╥﹏╥)", "cry", "sad"),
                        item("(｡•́︿•̀｡)", "sad", "soft"),
                        item("(っ- ‸ - ς)", "upset", "sad"),
                        item("ಥ_ಥ", "tears", "sad"),
                        item("(ノ_<。)", "cry", "upset"),
                    ),
            ),
            StringPaletteCategory(
                id = "angry",
                title = "Angry",
                glyph = "(ಠ益ಠ)",
                items =
                    listOf(
                        item("(ಠ益ಠ)", "rage", "angry"),
                        item("ヽ( `д´*)ノ", "angry", "shout"),
                        item("(ง'̀-'́)ง", "fight", "determined"),
                        item("(╬ಠ益ಠ)", "furious", "rage"),
                        item("凸(￣ヘ￣)", "rude", "angry"),
                    ),
            ),
            StringPaletteCategory(
                id = "animals",
                title = "Animals",
                glyph = "ʕ•ᴥ•ʔ",
                items =
                    listOf(
                        item("ʕ•ᴥ•ʔ", "bear", "animal"),
                        item("ฅ^•ﻌ•^ฅ", "cat", "animal"),
                        item("(=^･ω･^=)", "cat", "animal"),
                        item("U・ᴥ・U", "dog", "animal"),
                        item("(•ө•)♡", "bird", "animal", "love"),
                    ),
            ),
            StringPaletteCategory(
                id = "shrug",
                title = "Shrug & React",
                glyph = "¯\\_(ツ)_/¯",
                items =
                    listOf(
                        item("¯\\_(ツ)_/¯", "shrug", "react"),
                        item("ಠ_ಠ", "disapprove", "react"),
                        item("(・_・;)", "awkward", "react"),
                        item("(⊙_⊙)", "shock", "react"),
                        item("(・・ ) ?", "confused", "react"),
                    ),
            ),
        ).map { category ->
            category.copy(items = category.items + expansion[category.id].orEmpty())
        }

    val allItems: List<StringPaletteItem>
        get() = categories.flatMap(StringPaletteCategory::items)

    fun search(query: String): List<StringPaletteItem> {
        val needle = query.trim().lowercase()
        if (needle.isEmpty()) return allItems

        return allItems.filter { entry ->
            entry.text.contains(query, ignoreCase = true) ||
                entry.label?.contains(needle, ignoreCase = true) == true ||
                entry.tags.any { it.contains(needle, ignoreCase = true) }
        }
    }

    private fun item(
        text: String,
        vararg tags: String,
    ): StringPaletteItem =
        StringPaletteItem(
            text = text,
            label = tags.firstOrNull(),
            tags = tags.toSet(),
        )
}
