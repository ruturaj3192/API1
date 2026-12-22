package com.splashpatrol.game

/**
 * A bottle skin. Colours are RRGGBB; [strength] multiplies the damage each drop does.
 * A blank accent means "follow the world you are in".
 */
class Skin(
    val name: String,
    val accent: String,
    val shell: String,
    val liquid: String,
    val stream: String,
    val strength: Float,
    val price: Long,
) {
    val isCola get() = name == "Coca-Cola"
}

/** Skin 0 is free; the rest are bought with pretend money. */
val SKINS = listOf(
    Skin("Classic", "", "dfe7f5", "178cf2", "1a8cff", 1.0f, 0),
    Skin("Lime Fizz", "8ee000", "eaffd0", "58c322", "7be03a", 1.1f, 200),
    Skin("Grape Crush", "c45bff", "f0ddff", "7b2fbf", "a04ee8", 1.15f, 400),
    Skin("Frostbite", "9ef3ff", "ffffff", "4fd8ff", "a5ecff", 1.2f, 700),
    Skin("Magma", "ff3b30", "3a2020", "ff7a00", "ff8c1a", 1.3f, 1_000),
    Skin("Shadow", "ff2d75", "2a2f45", "5b2a86", "d13a8c", 1.4f, 1_500),
    Skin("Galaxy", "56f0d0", "241b55", "6a4cff", "8f7bff", 1.5f, 2_000),
    Skin("Solid Gold", "ffc400", "fff0b0", "f5a300", "ffd23c", 1.7f, 3_000),
    Skin("Coca-Cola", "e41e26", "a8705a", "3b130a", "7a3214", 2.0f, 5_000),
)
