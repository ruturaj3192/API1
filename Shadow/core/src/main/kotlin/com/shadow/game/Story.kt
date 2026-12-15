package com.shadow.game

/** The player's ninja: who they are, and the lore lines used by the game. */
/** Shown on the title screen so you can tell which build is installed. */
const val BUILD_TAG = "build 11 · gems · energy"
const val HERO_NAME = "Ren Tsukikage"
const val HERO_TITLE = "The Last Moon Shadow"

class StoryPage(val title: String, val text: String)

val STORY = listOf(
    StoryPage("THE MOON CLAN",
        "For three hundred years the Tsukikage clan guarded the Moon Lantern — a flame said to keep the shadow-realm sealed beneath the bamboo courtyard.\n\nThey fought only at night, and never for coin. Their masters taught one rule: a shadow that is seen is only a man."),
    StoryPage("THE NIGHT OF ASH",
        "You were twelve when the Storm Shogun marched on the courtyard. Eight champions broke the gates.\n\nYour own master, the Shadow Master, opened them from the inside. The Moon Lantern was carried away in the dark, and the dojo burned until dawn.\n\nYou were the only one who ran."),
    StoryPage("THE MOUNTAIN PASS",
        "Half-frozen, you crossed the Mountain Pass behind the snow-storm. The Ice Empress sealed the road behind you.\n\nAt the bottom, a stranger found you in the reeds: an old teacher named Hanae, who asked for no name and gave you hers instead — Sensei."),
    StoryPage("THE REED MARSH",
        "For years Sensei trained you in the marsh. Move through the dark. Wait in the reeds. Strike from behind.\n\nShe taught you to parry before you cut — \"the blade that waits wins\" — and to throw a star only when the enemy cannot see your hand."),
    StoryPage("THE OATH",
        "When Sensei died, she left you her scarf and one last lesson: a clan is not a place. It is a promise.\n\nYou tied the scarf, took the family blade, and swore to take back the Moon Lantern — defeat the eight champions, then the Shogun himself in Castle Keep."),
    StoryPage("THE EIGHT",
        "Shadow Master — your traitor teacher.\nOni Warlord — he broke the dojo walls.\nWind Tengu — the Shogun's eyes in the sky.\nPhantom Kitsune — she stole the clan's secrets.\nIron Samurai — sworn never to retreat.\nIce Empress — she froze the pass.\nStorm Shogun — holds the Moon Lantern.\nCrimson Berserker — burned the courtyard."),
    StoryPage("YOUR PATH",
        "Every wave is a step back toward the keep. Every rank is a promise kept — from Genin, to Jonin, to the day a Sensei of your own teaches the shadows to wait.\n\nThe lantern is still burning, Ren.\nGo and bring it home."),
)

val BOSS_LORE = mapOf(
    "boss" to "Your old master. He opened the gates.", "oni" to "He broke the dojo walls.", "tengu" to "The Shogun's eyes in the sky.", "phantom" to "She stole the clan's secrets.",
    "samurai" to "Sworn never to retreat.", "frost" to "She froze the pass behind you.", "shogun" to "He holds the Moon Lantern.", "berserker" to "He burned the courtyard.",
)

/** Sensei's words when you reach a new rank (index matches RANKS). */
val RANK_LORE = mapOf(
    1 to "Sensei: \"Hold your breath, then the blade.\"", 2 to "Sensei: \"Fear is a shadow. Walk through it.\"", 3 to "Sensei: \"You hear the wind before it moves.\"",
    4 to "\"The courtyard remembers your name.\"", 5 to "\"Now you teach the shadows to wait.\"", 6 to "\"No banner. No name. Only the mission.\"",
    7 to "\"The Shogun's champions fear your step.\"", 8 to "\"The clan's flame burns in you again.\"", 9 to "\"The Moon Lantern bows to no other.\"",
)

class TutStep(val id: String, val title: String, val text: String, val hint: String, val need: Int = 1)
val TUT_STEPS = listOf(
    TutStep("move", "MOVE", "Drag anywhere on the LEFT side of the screen to move.", "Keyboard: W A S D"),
    TutStep("camera", "CAMERA", "Drag on the empty RIGHT side to turn the camera.", "Keyboard: Q / E"),
    TutStep("slash", "SLASH", "Tap SLASH to strike the dummy. Land 3 hits.", "Keyboard: J", 3),
    TutStep("combo", "COMBO", "Tap SLASH three times in a row — the 3rd blow launches them.", "Keep tapping without pausing"),
    TutStep("dash", "DASH", "Tap DASH to dodge. You are untouchable while dashing — but it costs ENERGY (the gold bar).", "Keyboard: K"),
    TutStep("star", "SHURIKEN", "Tap STAR to throw a shuriken. They run out, then slowly refill.", "Keyboard: L"),
    TutStep("parry", "PARRY", "The ninja will strike. Tap BLOCK just as the red ! appears to PARRY and stun it.", "Hold BLOCK to guard. Keyboard: B"),
    TutStep("skill", "SKILL", "Hold the stick UP and tap SKILL for Rising Dragon. Down = Sweep, Left = Step, Right = Dash.", "Keyboard: I with W / A / S / D"),
    TutStep("stealth", "STEALTH", "Hold SNEAK, creep up behind the ? ninja and strike from behind.", "A hit from behind is an instant Shadow Kill. Keyboard: H"),
    TutStep("shadow", "SHADOW STRIKE", "Your Shadow meter is full. Tap SHADOW to teleport-slash every enemy.", "Keyboard: U"),
)
