package com.shadow.game

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.Preferences

class EType(
    val key: String, val name: String? = null, val boss: Boolean = false, val armor: Boolean = false, val guard: Boolean = false, val flying: Boolean = false,
    val hp: Float, val speed: Float, val wind: Float, val range: Float, val dmg: Float, val scale: Float, val body: Int, val scarf: Int,
    val cd0: Float, val cd1: Float, val pts: Int, val ab: List<String> = emptyList(), val abCd: Float = 0f, val chain: Float = -1f,
)

val BOSS_ORDER = listOf("boss", "oni", "tengu", "phantom", "samurai", "frost", "shogun", "berserker")
fun bossTier(wave: Int) = ((wave / 5f - 1f) / BOSS_ORDER.size).toInt()

val TYPES: Map<String, EType> = listOf(
    EType("grunt", hp = 3f, speed = 2.7f, wind = 0.5f, range = 2.1f, dmg = 10f, scale = 1f, body = 0x4a2a3a, scarf = 0xff4a4a, cd0 = 0.9f, cd1 = 1.8f, pts = 100),
    EType("fast", hp = 2f, speed = 5.0f, wind = 0.3f, range = 1.9f, dmg = 8f, scale = 0.95f, body = 0x244a3a, scarf = 0x3ad17a, cd0 = 0.5f, cd1 = 1.1f, pts = 150),
    EType("brute", armor = true, hp = 8f, speed = 2.0f, wind = 0.75f, range = 2.5f, dmg = 26f, scale = 1.25f, body = 0x4a2a56, scarf = 0xb85cff, cd0 = 1.0f, cd1 = 1.8f, pts = 400),
    EType("ronin", "Ronin", hp = 5f, speed = 3.4f, wind = 0.4f, range = 2.3f, dmg = 16f, scale = 1.1f, body = 0x3a3a46, scarf = 0xe0b040, cd0 = 0.7f, cd1 = 1.4f, pts = 250),
    EType("shade", "Shade", hp = 1.5f, speed = 6.2f, wind = 0.22f, range = 1.8f, dmg = 12f, scale = 0.9f, body = 0x12121c, scarf = 0x9a5cff, cd0 = 0.4f, cd1 = 0.9f, pts = 300),
    EType("jugg", "Juggernaut", armor = true, hp = 14f, speed = 1.7f, wind = 0.9f, range = 2.7f, dmg = 34f, scale = 1.5f, body = 0x5a3a2a, scarf = 0xff7a2a, cd0 = 1.1f, cd1 = 2.0f, pts = 700),
    EType("dummy", hp = 1e9f, speed = 0f, wind = 1f, range = 2f, dmg = 0f, scale = 1f, body = 0x8a6a3a, scarf = 0xe8e0c8, cd0 = 9f, cd1 = 9f, pts = 0),
    EType("boss", "SHADOW MASTER", boss = true, hp = 22f, speed = 3.0f, wind = 0.6f, range = 3.1f, dmg = 22f, scale = 1.5f, body = 0x5a4618, scarf = 0xffcf3a, cd0 = 0.6f, cd1 = 1.2f, pts = 1500),
    EType("oni", "ONI WARLORD", boss = true, armor = true, hp = 30f, speed = 2.3f, wind = 0.7f, range = 3.6f, dmg = 28f, scale = 1.9f, body = 0x8a2a2a, scarf = 0xff8a3a, cd0 = 0.8f, cd1 = 1.4f, pts = 2000, ab = listOf("slam"), abCd = 4.5f),
    EType("tengu", "WIND TENGU", boss = true, flying = true, hp = 24f, speed = 4.2f, wind = 0.45f, range = 2.6f, dmg = 16f, scale = 1.3f, body = 0x3a3a5a, scarf = 0xff5a5a, cd0 = 0.9f, cd1 = 1.6f, pts = 2800, ab = listOf("fan", "dive"), abCd = 3.2f),
    EType("phantom", "PHANTOM KITSUNE", boss = true, hp = 18f, speed = 5.0f, wind = 0.22f, range = 2.2f, dmg = 13f, scale = 1.05f, body = 0xd8d0f0, scarf = 0xb04aff, cd0 = 0.3f, cd1 = 0.7f, pts = 2200, ab = listOf("blink"), abCd = 3.0f, chain = 0.7f),
    EType("samurai", "IRON SAMURAI", boss = true, guard = true, hp = 28f, speed = 2.4f, wind = 0.6f, range = 3.1f, dmg = 26f, scale = 1.4f, body = 0x3a4252, scarf = 0xe0e6ff, cd0 = 0.8f, cd1 = 1.5f, pts = 2500, ab = listOf("wave"), abCd = 4f),
    EType("frost", "ICE EMPRESS", boss = true, hp = 26f, speed = 2.8f, wind = 0.6f, range = 3.0f, dmg = 20f, scale = 1.35f, body = 0xcfe8ff, scarf = 0x66ccff, cd0 = 0.8f, cd1 = 1.4f, pts = 2900, ab = listOf("nova", "shards", "nova"), abCd = 3.6f),
    EType("shogun", "STORM SHOGUN", boss = true, hp = 40f, speed = 3.0f, wind = 0.55f, range = 3.3f, dmg = 24f, scale = 1.6f, body = 0x4a1a2a, scarf = 0xffd24a, cd0 = 0.7f, cd1 = 1.3f, pts = 3500, ab = listOf("lightning", "summon", "lightning"), abCd = 5f),
    EType("berserker", "CRIMSON BERSERKER", boss = true, hp = 34f, speed = 3.4f, wind = 0.4f, range = 3.0f, dmg = 24f, scale = 1.55f, body = 0x6a1a1a, scarf = 0xff3030, cd0 = 0.5f, cd1 = 1.0f, pts = 3200, ab = listOf("charge"), abCd = 4f),
).associateBy { it.key }

class Perk(val id: String, val name: String, val desc: String, val max: Int = 3)
val PERKS = listOf(
    Perk("swift", "Swift Blade", "Attacks are 12% faster"), Perk("might", "Heavy Hand", "+30% damage with everything"),
    Perk("guard", "Iron Guard", "Wider parry window, less chip damage"), Perk("ricochet", "Ricochet Stars", "Shuriken bounce on to another enemy"),
    Perk("surge", "Shadow Surge", "Shadow meter fills 50% faster"), Perk("vital", "Vitality", "+20 max HP and heal 30 now"),
    Perk("fleet", "Fleet Foot", "+10% movement speed"), Perk("cooldown", "Quick Hands", "Specials recharge 25% faster"),
    Perk("dashm", "Phantom Dash", "Dash recharges faster, longer invulnerability"), Perk("stars", "Star Pouch", "+2 shuriken and faster restock"),
    Perk("vamp", "Blood Moon", "Heal 2 HP for each enemy you defeat"), Perk("energy", "Second Wind", "+25 max energy and faster recovery"),
)

class Weapon(val key: String, val name: String, val reach: Float, val dur: Float, val dmg: Float, val kb: Float, val blade: Float, val w: Float, val cone: Float)
val WEAPONS = listOf(
    Weapon("katana", "Katana", 2.9f, 1f, 1f, 1f, 1f, 1f, 0.3f), Weapon("daggers", "Twin Daggers", 2.2f, 0.62f, 0.85f, 0.7f, 0.45f, 1.2f, 0.1f),
    Weapon("naginata", "Naginata", 4.3f, 1.15f, 1f, 1f, 1.75f, 0.8f, 0.55f), Weapon("odachi", "Odachi", 3.4f, 1.5f, 1.9f, 1.6f, 1.5f, 2.4f, 0.25f),
)
fun weapon(key: String) = WEAPONS.first { it.key == key }

class Skin(val id: String, val name: String, val body: Int, val scarf: Int, val desc: String, val need: (Profile) -> Boolean)
val SKINS = listOf(
    Skin("shadow", "Shadow", 0x15152a, 0x9b8bff, "Default") { true },
    Skin("crimson", "Crimson", 0x2a0f14, 0xff4a5a, "Reach wave 5") { it.bestWave >= 5 },
    Skin("jade", "Jade", 0x0f2a1f, 0x3ad17a, "Defeat the Oni Warlord") { (it.bossKills["oni"] ?: 0) > 0 },
    Skin("gold", "Gilded", 0x2a2210, 0xffd24a, "Defeat the Iron Samurai") { (it.bossKills["samurai"] ?: 0) > 0 },
    Skin("ghost", "Ghost", 0xcfd0e8, 0xb04aff, "Defeat the Phantom Kitsune") { (it.bossKills["phantom"] ?: 0) > 0 },
    Skin("neon", "Neon", 0x101030, 0x00e5ff, "Reach wave 25") { it.bestWave >= 25 },
)

class Ach(val id: String, val name: String, val desc: String)
val ACHS = listOf(
    Ach("first", "First Blood", "Defeat an enemy"), Ach("wave5", "Wave Rider", "Reach wave 5"), Ach("wave10", "Veteran", "Reach wave 10"), Ach("wave20", "Legend", "Reach wave 20"),
    Ach("combo15", "Combo Artist", "Land a 15-hit combo"), Ach("parry10", "Iron Wrists", "Perfect-parry 10 times"), Ach("stealth5", "Shadow Killer", "5 stealth kills"),
    Ach("bamboo", "Bamboo Cutter", "Fell bamboo onto enemies"), Ach("boom", "Fire in the Hole", "Blow up 3 enemies with one barrel"), Ach("flawless", "Flawless", "Beat a boss without being hit"),
    Ach("rush", "Rush Hour", "Defeat 5 bosses in Boss Rush"), Ach("daily", "Daily Grind", "Finish a Daily Challenge"), Ach("maps", "Globetrotter", "Reach wave 5 on every map"), Ach("armory", "Armory", "Own 4 different swords"), Ach("gearup", "Fully Geared", "Own every piece of gear"), Ach("tutorial", "Graduate", "Finish the tutorial"),
)

class ScoreRow(val s: Int, val w: String, val d: String)

/** Permanent upgrades bought with gems in the Gem Shop. */
class Upgrade(val id: String, val name: String, val desc: String, val max: Int = 5) { fun cost(level: Int) = 50 * (level + 1) }
val UPGRADES = listOf(
    Upgrade("body", "Iron Body", "+10 max HP at the start of every run"), Upgrade("breath", "Deep Breath", "+10 max energy"),
    Upgrade("edge", "Sharp Edge", "+5% damage with every attack"), Upgrade("luck", "Lucky Charm", "+20% gems from enemies"),
)

/** Ninja ranks: earned with XP from kills, waves, bosses and stealth. */
class Rank(val name: String, val xp: Int, val color: Int, val stripes: Int)
val RANKS = listOf(
    Rank("Academy Student", 0, 0x9a96c0, 0), Rank("Genin", 200, 0x8fe3a0, 1), Rank("Chunin", 700, 0x6ad1ff, 2), Rank("Special Jonin", 1600, 0x7d9bff, 3),
    Rank("Jonin", 3200, 0xb08aff, 4), Rank("Sensei", 4500, 0xd8a0ff, 5), Rank("ANBU", 6000, 0xff8a8a, 6), Rank("Shadow Blade", 10000, 0xffb84d, 7), Rank("Kage", 16000, 0xffd24a, 8), Rank("Legendary Shadow", 25000, 0xffffff, 9),
)
/** Permanent swords, weakest to strongest; each costs more than the last. Buy with spendable XP or with gems. Damage/reach stack on top of the weapon in hand. */
class Sword(val key: String, val name: String, val dmg: Float, val reach: Float, val color: Int, val xpCost: Int, val gemCost: Int, val desc: String, val event: Boolean = false)
val SWORDS = listOf(
    Sword("void", "Void Sword", 1.25f, 0.3f, 0x8a4cff, 300, 60, "Hits fill the Shadow meter faster"),
    Sword("fire", "Fire Sword", 1.55f, 0.5f, 0xff6a2a, 800, 150, "Every hit bursts into flame"),
    Sword("water", "Water Sword", 1.9f, 0.7f, 0x3ab8ff, 1600, 300, "Each hit heals you for 1 HP"),
    Sword("space", "Space Sword", 2.4f, 1.0f, 0xf0f4ff, 3000, 600, "Heavy hits slow time and surge your meter"),
    Sword("thunder", "Thunder Sword", 2.9f, 1.2f, 0xffe04a, 5000, 900, "Lightning chains to a nearby enemy"),
    Sword("candy", "Candy Cane Sword", 3.15f, 1.3f, 0xff4a5a, 6000, 1100, "Event: peppermint swirl heals you and drops gift gems", event = true),
    Sword("ice", "Ice Sword", 3.4f, 1.4f, 0x9fe8ff, 7500, 1400, "Freezes ordinary enemies in place"),
    Sword("dragon", "Dragon Sword", 4.0f, 1.7f, 0xff3a3a, 11000, 2200, "Dragonfire scorches everyone nearby and heals you"),
    Sword("galaxy", "Galaxy Sword", 5.0f, 2.2f, 0xff7af0, 16000, 3500, "A star-burst hits all nearby and surges your meter"),
    Sword("blood", "Blood Sword", 6.0f, 2.5f, 0xb01030, 22000, 4800, "Drinks life: heals 3 HP and fills your meter on every hit"),
    Sword("sun", "Sun Sword", 7.2f, 2.8f, 0xffd060, 30000, 6500, "Solar flare scorches everything in a wide ring"),
    Sword("time", "Time Sword", 8.6f, 3.1f, 0x40ffd0, 42000, 9000, "Every hit bends time and chains lightning-fast echoes"),
    Sword("god", "God Sword", 10.5f, 3.6f, 0xffffff, 60000, 15000, "Divine light heals you, burns all nearby and surges your meter"),
)

/** Gear: passive items. Once bought they work automatically in every run. Buy with spendable XP or gems. */
class Gear(val key: String, val name: String, val desc: String, val color: Int, val xpCost: Int, val gemCost: Int, val event: Boolean = false)
val GEARS = listOf(
    Gear("boots", "Ninja Sandals", "+12% movement speed", 0x8fe3a0, 150, 30),
    Gear("pouch", "Shuriken Pouch", "Carry 3 extra shuriken", 0xcfc8ff, 250, 50),
    Gear("armor", "Iron Armor", "+30 max HP", 0x9aa6c0, 400, 80),
    Gear("coin", "Lucky Coin", "+30% gems from enemies", 0xffd24a, 550, 110),
    Gear("santa", "Santa Hat", "Event: +15 max HP and +20% gems", 0xff4a4a, 650, 130, event = true),
    Gear("orb", "Chakra Orb", "+40 max energy", 0x6ad1ff, 750, 150),
    Gear("gourd", "Healing Gourd", "Heal 15 HP at the start of every wave", 0x6ae6a0, 1000, 200),
    Gear("scroll", "Scholar's Scroll", "+25% XP from everything", 0xd8a0ff, 1500, 300),
    Gear("cloak", "Shadow Cloak", "Shadow meter fills 40% faster", 0x8a6cff, 2200, 440),
    Gear("phoenix", "Phoenix Charm", "Once per run, rise again with half your HP", 0xff8a4a, 3500, 700),
)
/** Christmas event: December 1 to January 5 (set SHADOW_XMAS=1 to force it on for testing). */
fun xmasOn(): Boolean { if (System.getenv("SHADOW_XMAS") == "1") return true; val c = java.util.Calendar.getInstance(); val m = c.get(java.util.Calendar.MONTH) + 1; return m == 12 || (m == 1 && c.get(java.util.Calendar.DAY_OF_MONTH) <= 5) }
fun forgeSwords(p: Profile) = SWORDS.filter { !it.event || xmasOn() || p.swords.contains(it.key) }
fun forgeGear(p: Profile) = GEARS.filter { !it.event || xmasOn() || p.gear.contains(it.key) }
fun hasGear(p: Profile, k: String) = p.gear.contains(k)
fun swordByKey(k: String) = SWORDS.firstOrNull { it.key == k }
fun rankIndex(xp: Int): Int { var r = 0; for ((i, k) in RANKS.withIndex()) if (xp >= k.xp) r = i; return r }

/** Lifetime progress. Saved in the app's private preferences. */
class Profile {
    var gems = 0; var xpSpent = 0; var sword = ""; val swords = HashSet<String>(); val gear = HashSet<String>(); val upg = HashMap<String, Int>(); var tutorialDone = false; var tutorialOffered = false; var storySeen = false; var xp = 0; var bestWave = 0; var kills = 0; var parries = 0; var maxCombo = 0; var stealthKills = 0; var runs = 0; var skin = "shadow"
    val bossKills = HashMap<String, Int>(); val ach = HashSet<String>(); val mapWave5 = HashSet<String>()
    val board = HashMap<String, ArrayList<ScoreRow>>()

    fun load(p: Preferences) {
        gems = p.getInteger("gems"); p.getString("upg", "").split(",").filter { it.contains(":") }.forEach { val (k, v) = it.split(":"); upg[k] = v.toInt() }
        tutorialDone = p.getBoolean("tutorialDone", false); tutorialOffered = p.getBoolean("tutorialOffered", false); storySeen = p.getBoolean("storySeen", false); xp = p.getInteger("xp"); bestWave = p.getInteger("bestWave"); kills = p.getInteger("kills"); parries = p.getInteger("parries"); maxCombo = p.getInteger("maxCombo")
        stealthKills = p.getInteger("stealthKills"); runs = p.getInteger("runs"); skin = p.getString("skin", "shadow")
        xpSpent = p.getInteger("xpSpent"); sword = p.getString("sword", ""); swords.addAll(p.getString("swords", "").split(",").filter { it.isNotEmpty() }); gear.addAll(p.getString("gear", "").split(",").filter { it.isNotEmpty() })
        p.getString("bossKills", "").split(",").filter { it.contains(":") }.forEach { val (k, v) = it.split(":"); bossKills[k] = v.toInt() }
        ach.addAll(p.getString("ach", "").split(",").filter { it.isNotEmpty() }); mapWave5.addAll(p.getString("mapWave5", "").split(",").filter { it.isNotEmpty() })
        for (m in listOf("fight", "rush", "survival", "daily")) board[m] = ArrayList(p.getString("board_$m", "").split(";").filter { it.contains("|") }.map { val a = it.split("|"); ScoreRow(a[0].toInt(), a[1], a[2]) })
    }
    fun save(p: Preferences) {
        p.putInteger("gems", gems); p.putString("upg", upg.entries.joinToString(",") { "${it.key}:${it.value}" })
        p.putBoolean("tutorialDone", tutorialDone); p.putBoolean("tutorialOffered", tutorialOffered); p.putBoolean("storySeen", storySeen); p.putInteger("xp", xp); p.putInteger("bestWave", bestWave); p.putInteger("kills", kills); p.putInteger("parries", parries); p.putInteger("maxCombo", maxCombo)
        p.putInteger("stealthKills", stealthKills); p.putInteger("runs", runs); p.putString("skin", skin)
        p.putInteger("xpSpent", xpSpent); p.putString("sword", sword); p.putString("swords", swords.joinToString(",")); p.putString("gear", gear.joinToString(","))
        p.putString("bossKills", bossKills.entries.joinToString(",") { "${it.key}:${it.value}" }); p.putString("ach", ach.joinToString(",")); p.putString("mapWave5", mapWave5.joinToString(","))
        for ((m, rows) in board) p.putString("board_$m", rows.joinToString(";") { "${it.s}|${it.w}|${it.d}" })
        p.flush()
    }
    fun upgrade(id: String) = upg[id] ?: 0
    /** XP you can still spend; rank always uses lifetime [xp], so buying never lowers it. */
    val spendableXp get() = xp - xpSpent
    /** Adds a score to a mode's top-5 table and returns its rank (0 = new best), or -1 if it didn't make the table. */
    fun addScore(mode: String, score: Int, w: String): Int {
        val rows = board.getOrPut(mode) { ArrayList() }
        rows.add(ScoreRow(score, w, todayKey())); rows.sortByDescending { it.s }
        while (rows.size > 5) rows.removeAt(rows.size - 1)
        return rows.indexOfFirst { it.s == score && it.w == w }
    }
}

class Settings {
    var music = 0.55f; var sfx = 0.9f; var cam = 1f; var lefty = false; var perf = false; var shake = true; var haptics = true; var map = "bamboo"
    fun load(p: Preferences) {
        music = p.getFloat("music", 0.55f); sfx = p.getFloat("sfx", 0.9f); cam = p.getFloat("cam", 1f); lefty = p.getBoolean("lefty", false)
        perf = p.getBoolean("perf", false); shake = p.getBoolean("shake", true); haptics = p.getBoolean("haptics", true); map = p.getString("map", "bamboo")
    }
    fun save(p: Preferences) {
        p.putFloat("music", music); p.putFloat("sfx", sfx); p.putFloat("cam", cam); p.putBoolean("lefty", lefty); p.putBoolean("perf", perf)
        p.putBoolean("shake", shake); p.putBoolean("haptics", haptics); p.putString("map", map); p.flush()
    }
}

class DailyMod(val id: String, val name: String, val desc: String)
val DAILY_MODS = listOf(
    DailyMod("time", "DOUBLE TIME", "The whole game runs 40% faster"), DailyMod("noblock", "NO GUARD", "Blocking is disabled — dodge instead"),
    DailyMod("glass", "GLASS CANNON", "You have 50 HP but deal double damage"), DailyMod("iron", "IRON LEGION", "Enemies have double health but move slower"),
)
fun todayKey(): String { val c = java.util.Calendar.getInstance(); return String.format("%04d-%02d-%02d", c.get(java.util.Calendar.YEAR), c.get(java.util.Calendar.MONTH) + 1, c.get(java.util.Calendar.DAY_OF_MONTH)) }
fun dailyNum(): Int = todayKey().replace("-", "").toInt()
