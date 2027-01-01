package com.dessalines.thumbkey.emoji

import com.dessalines.thumbkey.inlineformat.InlineTriggerRules

/**
 * Local, non-destructive MessagEase-style lookup, adapted from the upstream harvest.
 * The editor is modified only when an explicit suggestion is selected.
 */
object EmojiShortcodeSearch {
    data class Match(val emoji: String, val alias: String)
    data class Suggestions(val trigger: String, val matches: List<Match>)

    const val MAX_READ = 64
    private val aliases = """
        😊 smile_blush happy
        😂 joy laugh tears
        ❤️ heart red_love
        👍 thumbsup like
        🥰 smiling_face_hearts love
        😁 grin happy
        🤣 rolling_on_floor_laughing rofl
        😍 heart_eyes love
        😘 kiss
        😢 cry sad tear
        😭 sob crying
        😅 sweat_smile
        😎 sunglasses cool
        🤔 thinking
        🙃 upside_down_face
        😉 wink
        😇 angel halo
        🥹 holding_back_tears
        🥺 pleading puppy_eyes
        😳 flushed embarrassed
        😴 sleeping tired
        🥱 yawn
        😡 angry rage
        🤯 mind_blown
        😱 scream scared
        🙄 rolling_eyes
        🤫 shush
        🤭 giggle
        🫠 melting_face
        🫡 salute
        🤗 hug
        👀 eyes look
        👋 wave hello goodbye
        🙏 pray thanks
        👏 clap applause
        🙌 raised_hands
        🤞 crossed_fingers
        ✌️ peace victory
        💪 muscle strong
        🫶 heart_hands
        👎 thumbsdown
        🤝 handshake
        🐟 fish
        🐠 tropical_fish
        🐡 blowfish pufferfish
        🎣 fishing_pole
        🦈 shark
        🪼 jellyfish
        🐬 dolphin
        🐳 whale
        🐙 octopus
        🦀 crab
        🦐 shrimp
        🦜 parrot bird
        🐦 bird
        🐤 chick
        🐧 penguin
        🦉 owl
        🦅 eagle
        🦆 duck
        🕊️ dove
        🦢 swan
        🦩 flamingo
        🐥 baby_chick
        🦊 fox
        🐈 cat
        🐱 cat_face
        🐕 dog
        🐶 dog_face
        🐇 rabbit bunny
        🦋 butterfly
        🐝 bee
        🐞 ladybug
        🐢 turtle
        🐍 snake
        🦎 lizard
        🐸 frog
        🐉 dragon
        🐴 horse
        🦄 unicorn
        🦔 hedgehog
        🐿️ chipmunk squirrel
        🦝 raccoon
        🦦 otter
        🐼 panda
        🐻 bear
        🦌 deer
        🦇 bat
        🩷 pink_heart
        🧡 orange_heart
        💛 yellow_heart
        💚 green_heart
        💙 blue_heart
        🩵 light_blue_heart
        💜 purple_heart
        🖤 black_heart
        🤍 white_heart
        🤎 brown_heart
        💔 broken_heart
        💕 two_hearts
        💖 sparkling_heart
        💗 growing_heart
        💓 beating_heart
        ✨ sparkles
        ⭐ star
        🌟 glowing_star
        💫 dizzy
        🌙 crescent_moon
        ☀️ sun
        🌈 rainbow
        🌧️ rain
        ⛈️ thunderstorm
        ❄️ snowflake
        🔥 fire
        💧 droplet water
        🌊 ocean wave
        🌻 sunflower
        🌹 rose
        🌷 tulip
        🌸 cherry_blossom
        🪻 hyacinth
        🌺 hibiscus
        🍀 four_leaf_clover
        🌱 seedling
        🍃 leaf
        🌿 herb
        🌳 tree
        🍄 mushroom
        🎉 tada party celebration
        🎊 confetti
        🎁 gift
        🎂 birthday_cake
        🥳 party_face
        🎶 notes music
        🎵 musical_note
        🎧 headphones
        🎸 guitar
        🎮 game_controller
        🕹️ joystick
        💻 laptop computer
        ⌨️ keyboard
        📱 phone
        💎 gem diamond
        👑 crown
        🪄 magic_wand
        🗝️ key
        🔑 key
        💡 light_bulb idea
        ✅ check
        ❌ cross
        ⚠️ warning
        ❓ question
        ❗ exclamation
        🍕 pizza
        🍔 burger
        🍟 fries
        🍓 strawberry
        🍰 cake
        🍦 ice_cream
        ☕ coffee
        🍵 tea
        🫖 teapot
        🥂 cheers
        🏠 house home
        ✈️ airplane flight
        🚗 car
        🏖️ beach
        🏔️ mountain
        🌴 palm_tree
    """.trimIndent().lines().map { line ->
        val (emoji, alias) = line.split(' ', limit = 2)
        Match(emoji, alias)
    }

    fun suggest(
        beforeCursor: CharSequence?,
        limit: Int = 24,
        delimiter: String = InlineTriggerRules.DEFAULT_EMOJI,
    ): Suggestions? {
        if (beforeCursor.isNullOrEmpty() || limit <= 0 || delimiter.length !in 2..4) return null
        val triggerPattern = Regex("(?:^|[\\s(\\[{])(${Regex.escape(delimiter)}[A-Za-z0-9_-]{0,32})$")
        val trigger = triggerPattern.find(beforeCursor)?.groupValues?.get(1) ?: return null
        val prefix = trigger.drop(delimiter.length).lowercase().replace('-', '_')
        val candidates = aliases.filter { match ->
            match.alias.split(' ').any { alias ->
                alias.startsWith(prefix) || alias.contains("_$prefix")
            }
        }.take(limit)
        return Suggestions(trigger, candidates)
    }
}
