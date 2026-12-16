package com.shadow.game

import com.badlogic.gdx.Gdx
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** Touch / keyboard state. The stick is in screen axes (x right, y up); buttons are named actions. */
class Controls {
    val held = HashSet<String>(); val press = HashSet<String>()
    var stickX = 0f; var stickY = 0f; var stickActive = false; var camDrag = false
    fun down(a: String) { if (held.add(a)) press.add(a) }
    fun up(a: String) { held.remove(a) }
    fun isHeld(a: String) = held.contains(a)
    fun clearAll() { held.clear(); press.clear(); stickX = 0f; stickY = 0f; stickActive = false }
}

/**
 * All the rules of SHADOW (ported from the web version): player, enemies, bosses, perks, weapons, props, stealth, modes.
 * It knows nothing about drawing — [ShadowGame] renders whatever lives in these lists.
 */
class Game(val settings: Settings, val profile: Profile, val sfx: Sfx, val music: MusicEngine, val ctl: Controls, val save: () -> Unit) {
    // ----- state -----
    var state = "title"; var paused = false; var screen: String? = null
    var mode = "fight"; var training = false
    val p = Player()
    val enemies = ArrayList<Enemy>(); val projs = ArrayList<Proj>(); val hazards = ArrayList<Hazard>(); val props = ArrayList<PropObj>()
    val pickups = ArrayList<Pickup>(); val floaters = ArrayList<Floater>(); val parts = ArrayList<Part>(); val trails = ArrayList<Trail>(); val decals = ArrayList<Decal>()
    val toasts = ArrayList<Toast>(); val gems = ArrayList<Gem>(); var runGems = 0
    lateinit var world: MapWorld
    var curMap = "bamboo"
    var camYaw = 0f; var shake = 0f; var hitStop = 0f; var banner = 0f; var bannerText = ""; var darken = 0f; var flash = 0f; var slowT = 0f; var tScale = 1f
    var wave = 0; var score = 0; var combo = 0; var comboT = 0f; var kills = 0; var time = 0f; var overT = 0f; var curTier = 0
    var tutStep = 0; var tutComplete = false; private var tutDelay = 0f; private var tutMove = 0f; private var tutCam = 0f; private var tutLastCam = 0f; private var tutLx = 0f; private var tutLz = 0f; private val tutBase = IntArray(8)
    var evHits = 0; var evStage3 = 0; var evDash = 0; var evStar = 0; var evParry = 0; var evSpecial = 0; var evStealth = 0; var evShadow = 0
    val ribbon = ArrayList<FloatArray>(); var fovKick = 0f; var cine = 0f; var comboPulse = 0f; var wantGhost = false; private var ghostT = 0f; private var dustT = 0f
    var phoenixUsed = false; var forgeTab = 0; var forgePage = 0; var runXp = 0; var bannerSub = ""; var storyPage = 0
    var bossHit = false; var bossesDown = 0; var surviveT = 0f; var nextBossT = 90f; var bossIdx = 0; var perkT = 50f; var lastRank = -1
    val spawnQ = ArrayList<String>(); var spawnT = 0f
    var perkChoices: List<Perk> = emptyList(); private var perkThen: (() -> Unit)? = null
    var trainLevel = 1; var god = true; var inf = true; var trainBoss = 0
    var dailyMod: DailyMod? = null; private var modNoBlock = false
    val stats = TrainStats()
    var noParticles = false
    var autoPerf = false

    class TrainStats { var hits = 0; var total = 0; var last = 0; var maxCombo = 0; val log = ArrayList<Pair<Float, Int>>() }

    init { rebuildPlayerLook() }

    // ----- helpers -----
    fun buzz(ms: Int) { if (settings.haptics) try { Gdx.input.vibrate(ms) } catch (e: Throwable) {} }
    fun floater(x: Float, y: Float, z: Float, text: String, color: Int = 0xffffff, size: Float = 16f) { floaters.add(Floater(x, y, z, text, color, size)) }
    fun burst(x: Float, y: Float, z: Float, color: Int, n: Int = 12, sp: Float = 5f, up: Float = 0f) {
        if (noParticles) return
        repeat(n) { if (parts.size > 320) return
            val a = Rand.plainRange(0f, TAU); val b = Rand.plainRange(-0.5f, 1f); val s = Rand.plainRange(1f, sp)
            parts.add(Part(x, y, z, cos(a) * s, b * s + up, sin(a) * s, Rand.plainRange(0.3f, 0.7f), color)) }
    }
    fun spark(x: Float, y: Float, z: Float, c: Int = 0xffffff) = burst(x, y, z, c, 10, 9f)
    fun pk(id: String) = p.perk(id)
    fun toast(t: String) { toasts.add(Toast(t)) }
    /** Awards rank XP (not in the training ground) and announces a promotion. */
    fun addXp(n: Int, force: Boolean = false) {
        if ((training && !force) || n <= 0) return
        val gained = if (hasGear("scroll")) (n * 1.25f).toInt() else n; val before = rankIndex(profile.xp); profile.xp += gained; runXp += gained; val after = rankIndex(profile.xp)
        if (after > before) { val r = RANKS[after]; toast("RANK UP — ${r.name}!"); RANK_LORE[after]?.let { toast(it) }; sfx.play("wave"); sfx.play("parry"); floater(p.x, 3.4f, p.z, "RANK UP: ${r.name}", r.color, 22f); save() }
    }
    fun unlock(id: String) { if (profile.ach.add(id)) { addXp(100); save(); toast("ACHIEVEMENT — " + ACHS.first { it.id == id }.name); sfx.play("parry") } }
    private fun R() = Rand.f()
    private fun rq(a: Float, b: Float) = Rand.range(a, b)
    fun rebuildPlayerLook() {
        val sk = SKINS.firstOrNull { it.id == profile.skin && it.need(profile) } ?: SKINS[0]
        p.rig = Rig(Look(sk.body, sk.scarf, 1f)); applyWeapon()
    }
    fun applyWeapon() {
        val w = weapon(p.weapon); val s = sword()
        p.rig.bladeLen = w.blade * (1f + (s?.reach ?: 0f) * 0.22f); p.rig.bladeW = w.w * (if (s != null) 1.25f else 1f)
        if (s != null) p.rig.blade.paint(s.color) else p.rig.blade.unpaint()
    }
    /** The equipped sword (null = none). */
    fun sword(): Sword? = swordByKey(profile.sword)?.takeIf { profile.swords.contains(it.key) }
    fun buySword(s: Sword, withXp: Boolean): Boolean {
        if (profile.swords.contains(s.key)) return false
        if (withXp) { if (profile.spendableXp < s.xpCost) return false; profile.xpSpent += s.xpCost } else { if (profile.gems < s.gemCost) return false; profile.gems -= s.gemCost }
        profile.swords.add(s.key); if (profile.swords.size >= 4) unlock("armory"); profile.sword = s.key; applyWeapon(); sfx.play("wave"); sfx.play("gem"); toast(s.name.uppercase() + " FORGED!"); save(); return true
    }
    fun hasGear(k: String) = profile.gear.contains(k)
    fun buyGear(it: Gear, withXp: Boolean): Boolean {
        if (profile.gear.contains(it.key)) return false
        if (withXp) { if (profile.spendableXp < it.xpCost) return false; profile.xpSpent += it.xpCost } else { if (profile.gems < it.gemCost) return false; profile.gems -= it.gemCost }
        profile.gear.add(it.key); if (profile.swords.size >= 4) unlock("armory"); if (GEARS.none { !it.event && !profile.gear.contains(it.key) }) unlock("gearup"); sfx.play("wave"); sfx.play("gem"); toast(it.name.uppercase() + " ACQUIRED!"); save(); return true
    }
    fun equipSword(key: String) { profile.sword = if (profile.sword == key) "" else key; applyWeapon(); sfx.play("wave"); save() }
    val scarfColor get() = (SKINS.firstOrNull { it.id == profile.skin && it.need(profile) } ?: SKINS[0]).scarf

    // ----- map -----
    fun setMap(id: String, force: Boolean = false) {
        if (!force && this::world.isInitialized && curMap == id) return
        if (this::world.isInitialized) world.dispose()
        curMap = id; world = MapWorld(MAPS[id]!!, settings.perf)
    }
    private fun pickMap() = if (settings.map == "random") MAP_ORDER[Rand.int(MAP_ORDER.size)] else (if (MAPS.containsKey(settings.map)) settings.map else "bamboo")
    fun cycleMap(d: Int) {
        val list = MAP_ORDER + "random"; val i = list.indexOf(settings.map).coerceAtLeast(0); settings.map = list[(i + d + list.size) % list.size]
        if (settings.map != "random") setMap(settings.map)
    }
    fun zoneAt(x: Float, z: Float) = world.zoneAt(x, z)
    fun inLight(x: Float, z: Float): Boolean {
        if (zoneAt(x, z) == "reeds") return false
        for (l in world.lamps) if (hyp(l[0] - x, l[1] - z) < world.def.lightR) return true
        for (pr in props) if (pr.type == "lantern" && hyp(pr.x - x, pr.z - z) < 4.5f) return true
        return false
    }
    val arena get() = world.def.arena
    /** Height of the highest platform under (x,z) that [y] can stand on (a little step-up is allowed). */
    private fun groundAt(x: Float, z: Float, y: Float): Float { var g = 0f
        for (p in world.platforms) if (p.top > g && p.top <= y + 0.3f && abs(x - p.x) < p.hw + 0.1f && abs(z - p.z) < p.hd + 0.1f) g = p.top
        return g }
    private fun resolveCollide(o: Ent) {
        for (p in world.platforms) if (o.y < p.top - 0.25f) {
            val dx = o.x - p.x; val dz = o.z - p.z; val px = p.hw + o.r - abs(dx); val pz = p.hd + o.r - abs(dz)
            if (px > 0f && pz > 0f) { if (px < pz) o.x += if (dx < 0f) -px else px else o.z += if (dz < 0f) -pz else pz }
        }
        for (c in world.colliders) {
            var dx = o.x - c.x; var dz = o.z - c.z; var d = hyp(dx, dz); val min = c.r + o.r
            if (d < 0.0001f) { dx = 1f; dz = 0f; d = 1f; o.x = c.x + 0.0001f }
            if (d < min) { val nx = dx / d; val nz = dz / d; val push = min - hyp(o.x - c.x, o.z - c.z); o.x += nx * push; o.z += nz * push
                if (o is Enemy && o.st == "walk") { o.x += -nz * o.orbit * 0.06f; o.z += nx * o.orbit * 0.06f } }
        }
    }
    fun hitsCollider(x: Float, z: Float, r: Float) = world.colliders.any { hyp(it.x - x, it.z - z) < it.r + r }
    private fun losBlocked(ax: Float, az: Float, bx: Float, bz: Float): Boolean {
        val vx = bx - ax; val vz = bz - az; val l2 = vx * vx + vz * vz
        for (c in world.colliders) { val t = clamp(((c.x - ax) * vx + (c.z - az) * vz) / (if (l2 == 0f) 1f else l2), 0f, 1f)
            if (hyp(c.x - (ax + vx * t), c.z - (az + vz * t)) < c.r) return true }
        return false
    }
    private fun clampArena(o: Ent, rad: Float) { val d = hyp(o.x, o.z); if (d > rad) { o.x *= rad / d; o.z *= rad / d } }

    // ----- flow -----
    fun startRun(m: String) {
        mode = m; training = m == "training" || m == "tutorial"; screen = null
        val mid = if (m == "daily") MAP_ORDER[dailyNum() % MAP_ORDER.size] else pickMap(); setMap(mid)
        clearWorld(); resetPlayer(); stats.hits = 0; stats.total = 0; stats.last = 0; stats.maxCombo = 0; stats.log.clear()
        if (training) { trainLevel = 1; god = true; inf = true }
        state = "play"; paused = false; score = 0; wave = 0; combo = 0; comboT = 0f; kills = 0; time = 0f; hitStop = 0f; darken = 0f; overT = 0f; slowT = 0f
        phoenixUsed = false; runXp = 0; runGems = 0; surviveT = 0f; nextBossT = 90f; bossIdx = 0; perkT = 50f; bossesDown = 0; bossHit = false; curTier = 0; lastRank = -1; tScale = 1f; modNoBlock = false; dailyMod = null
        Rand.seeded = null; camYaw = 0f; ctl.clearAll()
        if (m == "daily") {
            Rand.seeded = java.util.Random(dailyNum().toLong()); dailyMod = DAILY_MODS[dailyNum() % DAILY_MODS.size]
            if (dailyMod!!.id == "time") tScale = 1.4f; if (dailyMod!!.id == "noblock") modNoBlock = true; if (dailyMod!!.id == "glass") { p.maxHp = 50f; p.hp = 50f }
        }
        when {
            training -> { wave = 1; banner = 3f; bannerText = if (m == "tutorial") "TUTORIAL" else "TRAINING GROUND"; bannerSub = if (m == "tutorial") "Sensei will guide you" else ""; if (m == "tutorial") tutInit() }
            m == "survival" -> { wave = 1; banner = 3f; bannerText = "SURVIVAL"; spawnT = 1f }
            else -> { nextWave(); if (m == "daily") { banner = 3.4f; bannerText = dailyMod!!.name + " — " + dailyMod!!.desc } }
        }
        music.inGame = true; music.mode = "normal"; music.paused = false
    }
    fun goTitle() {
        clearWorld(); resetPlayer(); save(); training = false; mode = "fight"; state = "title"; paused = false; screen = null; wave = 0; tScale = 1f
        music.inGame = false; music.mode = "normal"; ctl.clearAll()
        if (settings.map != "random" && MAPS.containsKey(settings.map)) setMap(settings.map)
    }
    fun togglePause() {
        if (state != "play" || screen == "perk") return
        if (screen != null) { screen = null; return }
        paused = !paused; ctl.clearAll(); if (!paused) save()
    }
    private fun gameOver() {
        state = "over"; overT = 0f; sfx.play("over"); profile.runs++
        if (mode == "survival") score += floor(surviveT).toInt() * 5
        addXp(score / 50)
        if (!training) {
            lastRank = profile.addScore(mode, score, if (mode == "survival") "${floor(surviveT).toInt()}s" else "W$wave")
            if (mode == "daily") unlock("daily")
        }
        save()
    }
    private fun resetPlayer() {
        p.apply {
            alive = true; x = 0f; z = 6f; y = 0f; vx = 0f; vz = 0f; vy = 0f; face = PIf; maxHp = 100f + 10f * profile.upgrade("body") + (if (hasGear("armor")) 30f else 0f) + (if (hasGear("santa")) 15f else 0f); hp = maxHp; st = "idle"; atkT = 0f; stage = 0; comboWin = 0f; buf = 0f
            dashT = 0f; dashCd = 0f; inv = 0f; block = false; hurtT = 0f; ammo = 5; ammoT = 0f; starCd = 0f; meter = 0f; ground = true; specT = 0f; t = 0f; fade = 0f
            energy = 100f; energyDelay = 0f; lowFlash = 0f; sneak = false; slowT = 0f; sp = null; perks.clear(); weapon = "katana"; r = 0.5f; skillT = 0f
            for (k in listOf("rise", "sweep", "step", "cres")) spCd[k] = 0f
        }
        rebuildPlayerLook()
    }
    private fun clearWorld() {
        enemies.clear(); projs.clear(); hazards.clear(); props.clear(); pickups.clear(); gems.clear(); floaters.clear(); parts.clear(); trails.clear(); decals.clear(); spawnQ.clear()
    }

    // ----- perks -----
    fun openPerks(then: (() -> Unit)?) {
        perkChoices = PERKS.filter { pk(it.id) < it.max }.shuffled().take(3); perkThen = then
        if (perkChoices.isEmpty()) { then?.invoke(); return }
        screen = "perk"; ctl.clearAll()
    }
    fun pickPerk(i: Int) {
        val c = perkChoices.getOrNull(i) ?: return
        p.perks[c.id] = min(c.max, pk(c.id) + 1); if (c.id == "vital") { p.maxHp += 20; p.hp = min(p.maxHp, p.hp + 30) }
        sfx.play("wave"); floater(p.x, 3.2f, p.z, c.name + " Lv " + pk(c.id), 0xffd77a, 20f)
        screen = null; val t = perkThen; perkThen = null; t?.invoke()
    }

    // ----- waves -----
    private fun nextWave() {
        wave++; sfx.play("wave")
        if (!p.alive) { p.alive = true }
        p.hp = min(p.maxHp, p.hp + 25)
        if (wave > profile.bestWave) { profile.bestWave = wave; save() }
        if (wave >= 5) { unlock("wave5"); profile.mapWave5.add(curMap); if (MAP_ORDER.all { profile.mapWave5.contains(it) }) unlock("maps") }
        if (wave >= 10) unlock("wave10"); if (wave >= 20) unlock("wave20")
        if (wave > 1 && hasGear("gourd") && p.alive) { p.hp = min(p.maxHp, p.hp + 15f); floater(p.x, 2.6f, p.z, "+15 HP", 0x6ae6a0, 16f) }
        if (wave > 1) { addXp(20 + 5 * wave); if (!training) { val b = 5 + wave / 2; profile.gems += b; runGems += b; floater(p.x, 3f, p.z, "+$b ◆", 0x6ae6ff, 18f) } }      // cleared the previous wave
        spawnQ.clear()
        if (mode == "rush") {
            val bi = wave - 1; val t = BOSS_ORDER[bi % BOSS_ORDER.size]; curTier = bi / BOSS_ORDER.size
            bannerText = "BOSS $wave — ${if (curTier > 0) "ASCENDED " else ""}${TYPES[t]!!.name}"; bannerSub = BOSS_LORE[t] ?: ""; banner = 2.6f; sfx.bossIn(t); cine = 2.6f; spawnQ.add(t); spawnT = 1.5f; return
        }
        val boss = wave % 5 == 0; val bossType = BOSS_ORDER[((wave / 5 - 1).coerceAtLeast(0)) % BOSS_ORDER.size]; curTier = if (boss) bossTier(wave) else 0
        bannerText = if (boss) "BOSS — ${if (curTier > 0) "ASCENDED " else ""}${TYPES[bossType]!!.name}" else "WAVE $wave"; bannerSub = if (boss) BOSS_LORE[bossType] ?: "" else ""; banner = 2.6f
        if (boss) { sfx.bossIn(bossType); cine = 2.6f }
        val grunts = 2 + floor(wave * 1.2f).toInt(); val fast = if (wave >= 2) wave / 2 else 0
        repeat(grunts) { spawnQ.add("grunt") }; repeat(fast) { spawnQ.add("fast") }
        if (wave >= 4) repeat((wave - 1) / 3) { spawnQ.add("brute") }
        if (wave >= 6) repeat((wave - 3) / 3) { spawnQ.add("ronin") }
        if (wave >= 8) repeat((wave - 5) / 3) { spawnQ.add("shade") }
        if (wave >= 12) repeat((wave - 9) / 3) { spawnQ.add("jugg") }
        spawnQ.shuffle(); if (boss) { while (spawnQ.size > wave / 2) spawnQ.removeAt(spawnQ.size - 1); spawnQ.add(0, bossType) }
        spawnT = 1.5f; spawnProps()
    }
    private fun waveCleared() = openPerks { nextWave() }
    fun startWaveForTest() = nextWave()

    fun spawnEnemy(type: String, sx: Float? = null, sz: Float? = null, forced: Boolean = false): Enemy {
        val T = TYPES[type]!!; val d = wave - 1; val a = rq(0f, TAU); val tier = if (T.boss && !training) curTier else 0
        var px = sx; var pz = sz
        val unaware = !forced && !T.boss && type != "dummy" && !training && wave >= 2 && R() < 0.55f
        if (unaware && px == null) {
            var tries = 0; var qx: Float; var qz: Float
            do { val aa = rq(0f, TAU); qx = cos(aa) * rq(4f, 12f); qz = sin(aa) * rq(4f, 12f); tries++ } while (tries < 8 && hyp(p.x - qx, p.z - qz) < 8f)
            px = qx; pz = qz
        }
        val iron = mode == "daily" && dailyMod?.id == "iron"
        val e = Enemy(type, T)
        e.x = px ?: (cos(a) * (arena + 1.5f)); e.z = pz ?: (sin(a) * (arena + 1.5f)); e.seed = Rand.plainRange(0f, 6f)
        e.spd = (1f + min(0.65f, d * 0.055f)) * (if (iron) 0.8f else 1f); e.windMul = max(0.5f, 1f - d * 0.035f); e.cdMul = max(0.35f, 1f - d * 0.05f); e.dmgMul = 1f + min(1.2f, d * 0.06f)
        e.chain = if (T.chain >= 0f) T.chain else min(0.6f, max(0f, (wave - 4) * 0.1f)); e.ranged = type == "grunt" && wave >= 6 && R() < 0.3f
        e.hp = ((T.hp + (if (T.boss) wave * 2f else floor(d / 3f))) * (1 + 0.6f * tier) * (if (iron) 2f else 1f)).let { kotlin.math.round(it) }
        e.tier = tier; e.name = (if (tier > 0) "ASCENDED " else "") + (T.name ?: ""); e.abCd = if (T.ab.isNotEmpty()) rnd(2f, 3.5f) else 0f
        e.r = 0.5f * T.scale; e.cd = rnd(0.5f, 1.2f); e.hold = R() < 0.4f; e.shootCd = rnd(2f, 4f); e.orbit = if (R() < 0.5f) 1f else -1f
        e.unaware = unaware; e.wait = rnd(0f, 2f); e.musicAt = if (T.boss) System.currentTimeMillis() + 2400 else 0L
        if (tier > 0) { e.dmgMul *= 1 + 0.25f * tier; e.spd *= 1 + 0.05f * tier }
        e.maxHp = e.hp; e.face = if (sx != null) atan2(p.x - e.x, p.z - e.z) else atan2(-e.x, -e.z)
        e.rig = Rig(Look(T.body, T.scarf, T.scale, if (T.boss) type else null))
        if (T.boss) bossHit = false
        enemies.add(e); return e
    }

    // ----- props & pickups -----
    private fun spawnProps() {
        if (training) return
        val want = mapOf("barrel" to 2, "lantern" to 1, "bamboo" to 1)
        for ((t, n) in want) { var have = props.count { it.type == t }
            while (have++ < n) { var x: Float; var z: Float; var k = 0
                do { val a = rq(0f, TAU); val r = rq(4f, 13f); x = cos(a) * r; z = sin(a) * r; k++ } while (k < 10 && (hyp(p.x - x, p.z - z) < 4f || props.any { hyp(it.x - x, it.z - z) < 3f } || hitsCollider(x, z, 1.6f)))
                props.add(PropObj(t, x, z)) } }
    }
    private fun damageProps(cx: Float, cz: Float, reach: Float, fx: Float? = null, fz: Float? = null, cone: Float = 0.3f) {
        for (pr in props.toList()) { if (pr.broken) continue; val dx = pr.x - cx; val dz = pr.z - cz; val d = hyp(dx, dz)
            if (d < reach + pr.r && (fx == null || d < 1f || (dx * fx + dz * fz!!) / d > cone)) breakProp(pr, dx / max(d, 0.001f), dz / max(d, 0.001f)) }
    }
    private fun breakProp(pr: PropObj, dx: Float, dz: Float) {
        if (pr.broken) return; pr.broken = true; props.remove(pr)
        when (pr.type) {
            "barrel" -> {
                burst(pr.x, 0.8f, pr.z, 0xff8a2a, 40, 10f, 4f); burst(pr.x, 0.8f, pr.z, 0xffe070, 24, 6f, 3f); sfx.play("heavy"); sfx.play("special"); shake = max(shake, 16f); hitStop = 0.1f
                var n = 0
                for (e in enemies.toList()) { if (e.dead) continue; val ex = e.x - pr.x; val ez = e.z - pr.z; val d = max(hyp(ex, ez), 0.01f); if (d < 4.6f) { n++; damageEnemy(e, 3f, ex / d, ez / d, 8f, 6f) } }
                if (hyp(p.x - pr.x, p.z - pr.z) < 4.2f) hurtPlayer(14f, pr.x, pr.z, hazard = true)
                if (n >= 3) unlock("boom"); floater(pr.x, 2.5f, pr.z, "BOOM!", 0xffb84d, 24f)
                for (o in props.toList()) if (o.type == "barrel" && hyp(o.x - pr.x, o.z - pr.z) < 4.6f) breakProp(o, 0f, 0f)
            }
            "lantern" -> { burst(pr.x, 2.2f, pr.z, 0xffd070, 26, 6f, 3f); sfx.play("parry"); p.hp = min(p.maxHp, p.hp + 20); floater(p.x, 3f, p.z, "+20 HP", 0x8fe38f, 18f) }
            else -> {
                burst(pr.x, 1.5f, pr.z, 0x6ad17a, 30, 7f, 3f); sfx.play("heavy"); shake = max(shake, 8f); var n = 0
                for (e in enemies.toList()) { if (e.dead) continue; val ex = e.x - pr.x; val ez = e.z - pr.z; val d = max(hyp(ex, ez), 0.01f)
                    if (d < 5f && (d < 1.5f || (ex * dx + ez * dz) / d > 0.2f)) { n++; damageEnemy(e, 2f, ex / d, ez / d, 4f, 2f); if (e.st == "hurt") { e.t = 1.3f; e.hurtT = 0.5f } } }
                floater(pr.x, 3f, pr.z, "TIMBER!", 0x8fe38f, 22f); if (n > 0) unlock("bamboo")
            }
        }
    }
    private fun spawnPickup(x: Float, z: Float, w: String) { pickups.add(Pickup(x, z, w)); floater(x, 2.2f, z, weapon(w).name, 0xffd24a, 16f) }
    private fun updatePickups(dt: Float) {
        for (pu in pickups) { pu.t += dt; pu.life -= dt
            if (p.alive && hyp(p.x - pu.x, p.z - pu.z) < 1.3f) { p.weapon = pu.weapon; applyWeapon(); pu.life = 0f; sfx.play("wave"); floater(p.x, 3f, p.z, weapon(p.weapon).name + "!", 0xffd24a, 20f); burst(p.x, 1.2f, p.z, 0xffd24a, 16, 5f) } }
        pickups.removeAll { it.life <= 0f }
    }
    fun cycleWeapon() { p.weapon = WEAPONS[(WEAPONS.indexOfFirst { it.key == p.weapon } + 1) % WEAPONS.size].key; applyWeapon(); floater(p.x, 3f, p.z, weapon(p.weapon).name, 0xffd77a, 18f) }

    // ----- combat -----
    private fun addMeter(n: Float) { p.meter = min(100f, p.meter + n * (1 + 0.5f * pk("surge") + (if (hasGear("cloak")) 0.4f else 0f))) }
    private fun groundSpark(x: Float, z: Float, color: Int) { if (decals.size < 14) decals.add(Decal(x, z, color)) }
    private fun alertNear(e: Enemy, r: Float) { for (o in enemies) if (o.unaware && o !== e && hyp(o.x - e.x, o.z - e.z) < r) { o.unaware = false; floater(o.x, 3f, o.z, "!", 0xffd24a, 26f) } }

    fun damageEnemy(e: Enemy, dmg0: Float, dx: Float, dz: Float, kb: Float, launch: Float = 0f) {
        var dmg = dmg0
        if (e.T.guard && e.st == "walk" && dmg < 2f && -(dx * sin(e.face) + dz * cos(e.face)) > 0.3f) {      // Iron Samurai guards light frontal hits
            sfx.play("block"); spark(e.x, e.y + 1.6f, e.z, 0xcccccc); e.vx = dx * 1.5f; e.vz = dz * 1.5f; floater(e.x, e.y + 3.2f * e.T.scale, e.z, "GUARD", 0x99aabb); return
        }
        dmg *= (1 + 0.3f * pk("might")) * (1 + 0.05f * profile.upgrade("edge")); if (mode == "daily" && dailyMod?.id == "glass") dmg *= 2f; if (e.expose > 0f) dmg *= 1.6f
        var stealthKill = false
        if (e.unaware) {
            e.unaware = false
            if (!e.T.boss && e.type != "dummy") { if (dx * sin(e.face) + dz * cos(e.face) > 0.35f) { dmg = 999f; stealthKill = true } else dmg *= 2f }
            alertNear(e, 7f)
        }
        e.hp -= dmg
        val armor = ((e.T.boss || e.T.armor) && (e.st == "windup" || e.st == "strike" || e.st == "charge")) || e.st == "stun"
        if (!armor) { e.st = "hurt"; e.t = 0.3f; e.hurtT = 0.3f; e.vx = dx * kb; e.vz = dz * kb; if (launch > 0f) { e.vy = launch; e.ground = false }; e.ab = null }
        else { e.vx = dx * kb * 0.2f; e.vz = dz * kb * 0.2f }
        combo++; comboPulse = 1f; comboT = 2.2f; addMeter(min(dmg, 5f) * 4); score += 10 * min(combo, 10)
        if (combo > profile.maxCombo) profile.maxCombo = combo; if (combo >= 15) unlock("combo15")
        spark(e.x, e.y + 1.4f * e.T.scale, e.z, 0xffe9a0); groundSpark(e.x, e.z, 0xffc070)
        if (training) { stats.hits++; stats.total += (dmg * 10).toInt(); stats.last = (dmg * 10).toInt(); stats.maxCombo = max(stats.maxCombo, combo); stats.log.add(time to (dmg * 10).toInt())
            floater(e.x + rnd(-0.3f, 0.3f), e.y + 2.9f * e.T.scale, e.z, "-" + (dmg * 10).toInt(), if (dmg >= 2f) 0xffb84d else 0xffffff, if (dmg >= 2f) 22f else 16f) }
        if (stealthKill) { floater(e.x, e.y + 3.4f, e.z, "SHADOW KILL! +150", 0xb9adff, 22f); score += 150; profile.stealthKills++; evStealth++; addXp(15); if (profile.stealthKills >= 5) unlock("stealth5"); sfx.play("stealth") }
        if (e.hp <= 0f) killEnemy(e, dx, dz)
    }
    private fun killEnemy(e: Enemy, dx: Float, dz: Float) {
        e.st = "dead"; e.t = 0f; e.vx = dx * 6f; e.vz = dz * 6f; e.vy = 5f; e.ground = false; e.ab = null
        burst(e.x, e.y + 1.2f, e.z, 0xd43b3b, 24, 7f, 2f)
        val pts = e.T.pts + combo * 10; score += pts; kills++; profile.kills++; unlock("first")
        if (!training && e.type != "dummy") dropGems(e.x, e.z, ((if (e.T.boss) 25 + 10 * e.tier else when (e.type) { "jugg" -> 9; "brute" -> 4; "ronin" -> 5; "shade" -> 4; "fast" -> 2; else -> 1 }) * (1 + 0.2f * profile.upgrade("luck") + (if (hasGear("coin")) 0.3f else 0f) + (if (hasGear("santa")) 0.2f else 0f) + (if (xmasOn()) 0.25f else 0f))).toInt().coerceAtLeast(1))
        if (xmasOn() && !training && e.type != "dummy" && Rand.plainF() < (if (curMap == "xmas") 0.28f else 0.16f)) { dropGems(e.x + 0.6f, e.z, 5 + wave / 2); floater(e.x, e.y + 3.2f, e.z, "GIFT!", 0xff5a5a, 22f) }
        addXp(if (e.T.boss) 200 + 100 * e.tier else when (e.type) { "jugg" -> 60; "brute" -> 30; "ronin" -> 35; "shade" -> 30; "fast" -> 15; else -> 10 })
        floater(e.x, e.y + 3f * e.T.scale, e.z, "+$pts", 0xffd77a, 18f)
        if (e.T.boss) fovKick = -12f
        sfx.play("heavy"); buzz(if (e.T.boss) 140 else 25); shake = if (e.T.boss) 20f else 8f; hitStop = if (e.T.boss) 0.25f else 0.08f
        val vl = pk("vamp"); if (vl > 0 && p.alive) p.hp = min(p.maxHp, p.hp + 2 * vl)
        if (e.T.boss) {
            profile.bossKills[e.type] = (profile.bossKills[e.type] ?: 0) + 1; bossesDown++; if (!bossHit) unlock("flawless"); if (mode == "rush" && bossesDown >= 5) unlock("rush")
            val opts = WEAPONS.filter { it.key != p.weapon }; spawnPickup(e.x, e.z, opts[Rand.int(opts.size)].key); save()
        } else if (!training && e.type != "dummy" && Rand.plainF() < 0.1f) { val opts = WEAPONS.filter { it.key != p.weapon }; spawnPickup(e.x, e.z, opts[Rand.int(opts.size)].key) }
        if (!training && mode != "survival" && enemies.none { it !== e && !it.dead } && spawnQ.isEmpty()) { slowT = if (e.T.boss) 1.3f else 0.9f; floater(e.x, e.y + 4f, e.z, if (e.T.boss) "VICTORY!" else "FINISH!", 0xffffff, 26f) }
    }
    fun nearestEnemy(maxD: Float): Enemy? { var best: Enemy? = null; var bd = maxD; for (e in enemies) if (!e.dead) { val d = hyp(e.x - p.x, e.z - p.z); if (d < bd) { bd = d; best = e } }; return best }

    private fun playerStrike() {
        val w = weapon(p.weapon); val sw = sword(); val reach = w.reach + (sw?.reach ?: 0f); val st = p.stage; val dmg = (if (st == 3) 2f else 1f) * w.dmg * (sw?.dmg ?: 1f); val kb = (if (st == 3) 9f else 4f) * w.kb; val launch = if (st == 3) 6f else 0f
        val fx = sin(p.face); val fz = cos(p.face); var hit = false
        for (e in enemies.toList()) {
            if (e.dead) continue
            val dx = e.x - p.x; val dz = e.z - p.z; val d = max(hyp(dx, dz), 0.001f)
            if (d < reach + e.r && (d < 0.9f || (dx * fx + dz * fz) / d > w.cone) && abs(e.y - p.y) < 2f) { damageEnemy(e, dmg, dx / d, dz / d, kb, launch); hit = true }
        }
        damageProps(p.x, p.z, reach, fx, fz, w.cone)
        if (hit && sw != null) when (sw.key) {
            "void" -> addMeter(4f)
            "fire" -> burst(p.x + fx * 2f, 1.2f, p.z + fz * 2f, 0xff7a2a, 14, 6f, 2f)
            "water" -> { p.hp = min(p.maxHp, p.hp + 1f); burst(p.x + fx * 2f, 1.2f, p.z + fz * 2f, 0x6ad1ff, 8, 4f, 1f) }
            "thunder" -> { val tgt = enemies.filter { !it.dead && hyp(it.x - p.x, it.z - p.z) > reach }.minByOrNull { hyp(it.x - p.x, it.z - p.z) }?.takeIf { hyp(it.x - p.x, it.z - p.z) < 8f }
                if (tgt != null) { val ddx = tgt.x - p.x; val ddz = tgt.z - p.z; val dd = max(hyp(ddx, ddz), 0.001f); damageEnemy(tgt, dmg * 0.5f, ddx / dd, ddz / dd, 2f, 0f); burst(tgt.x, 1.4f, tgt.z, 0xffe04a, 16, 7f, 2f) } }
            "ice" -> { for (e in enemies) if (!e.dead && !e.T.boss && hyp(e.x - p.x, e.z - p.z) < reach + e.r && e.st != "stun") { e.st = "stun"; e.t = 0.9f; burst(e.x, 1.2f, e.z, 0x9fe8ff, 12, 4f, 1f) } }
            "dragon" -> { p.hp = min(p.maxHp, p.hp + 2f); burst(p.x + fx * 2f, 1.2f, p.z + fz * 2f, 0xff4a2a, 22, 7f, 2f)
                for (e in enemies.toList()) if (!e.dead && hyp(e.x - p.x, e.z - p.z) < 3f) { val ddx = e.x - p.x; val ddz = e.z - p.z; val dd = max(hyp(ddx, ddz), 0.001f); damageEnemy(e, dmg * 0.25f, ddx / dd, ddz / dd, 1f, 0f) } }
            "galaxy" -> { addMeter(6f); if (st == 3) slowT = max(slowT, 0.3f); burst(p.x, 1.4f, p.z, 0xff7af0, 26, 8f, 2f)
                for (e in enemies.toList()) if (!e.dead && hyp(e.x - p.x, e.z - p.z) < 3.4f) { val ddx = e.x - p.x; val ddz = e.z - p.z; val dd = max(hyp(ddx, ddz), 0.001f); damageEnemy(e, dmg * 0.4f, ddx / dd, ddz / dd, 2f, 0f) } }
            "candy" -> { p.hp = min(p.maxHp, p.hp + 1f); if (Rand.plainF() < 0.25f) dropGems(p.x + fx * 2f, p.z + fz * 2f, 2); burst(p.x + fx * 2f, 1.2f, p.z + fz * 2f, 0xff4a5a, 14, 6f, 2f) }
            "blood" -> { p.hp = min(p.maxHp, p.hp + 3f); addMeter(5f); burst(p.x + fx * 2f, 1.2f, p.z + fz * 2f, 0xb01030, 18, 6f, 2f) }
            "sun" -> { burst(p.x, 1.4f, p.z, 0xffd060, 30, 9f, 2f)
                for (e in enemies.toList()) if (!e.dead && hyp(e.x - p.x, e.z - p.z) < 4.6f) { val ddx = e.x - p.x; val ddz = e.z - p.z; val dd = max(hyp(ddx, ddz), 0.001f); damageEnemy(e, dmg * 0.3f, ddx / dd, ddz / dd, 1.5f, 0f) } }
            "time" -> { slowT = max(slowT, 0.2f); addMeter(3f); val tgt = enemies.filter { !it.dead }.minByOrNull { hyp(it.x - p.x, it.z - p.z) }
                if (tgt != null) { val ddx = tgt.x - p.x; val ddz = tgt.z - p.z; val dd = max(hyp(ddx, ddz), 0.001f); damageEnemy(tgt, dmg * 0.35f, ddx / dd, ddz / dd, 1f, 0f); burst(tgt.x, 1.4f, tgt.z, 0x40ffd0, 14, 6f, 1f) } }
            "god" -> { p.hp = min(p.maxHp, p.hp + 2f); addMeter(6f); burst(p.x, 1.4f, p.z, 0xffffff, 34, 10f, 3f)
                for (e in enemies.toList()) if (!e.dead && hyp(e.x - p.x, e.z - p.z) < 5f) { val ddx = e.x - p.x; val ddz = e.z - p.z; val dd = max(hyp(ddx, ddz), 0.001f); damageEnemy(e, dmg * 0.4f, ddx / dd, ddz / dd, 2f, 0f) } }
            "space" -> { addMeter(3f); if (st == 3) slowT = max(slowT, 0.25f); burst(p.x + fx * 2f, 1.3f, p.z + fz * 2f, 0xe8e8ff, 12, 6f, 1f) }
        }
        if (hit) { evHits++; if (st == 3) { evStage3++; fovKick = -5f }; sfx.play(if (st == 3) "heavy" else "hit"); hitStop = if (st == 3) 0.1f else 0.05f; shake = max(shake, if (st == 3) 9f else 4f) }
    }

    /** Returns true if the player actually took damage. [hazard] attacks (slams, lightning) have no facing so they can't be parried. */
    fun hurtPlayer(dmg: Float, fromX: Float, fromZ: Float, hazard: Boolean = false, attacker: Enemy? = null): Boolean {
        if (p.inv > 0f || !p.alive) return false
        var dx = fromX - p.x; var dz = fromZ - p.z; val d = max(hyp(dx, dz), 0.001f); dx /= d; dz /= d
        val front = dx * sin(p.face) + dz * cos(p.face) > 0.2f; val gl = pk("guard")
        if (p.block && front) {
            if (p.blockT < 0.2f + 0.08f * gl) {
                sfx.play("parry"); buzz(30); spark(p.x + dx, 1.4f, p.z + dz, 0x77ddff); hitStop = 0.1f; slowT = max(slowT, 0.4f); flash = max(flash, 0.55f); fovKick = -7f; burst(p.x + dx, 1.4f, p.z + dz, 0xffffff, 18, 9f); addMeter(20f); floater(p.x, 2.6f, p.z, "PARRY!", 0x77ddff, 20f)
                profile.parries++; evParry++; addXp(5); if (profile.parries >= 10) unlock("parry10")
                if (attacker != null) { attacker.st = "hurt"; attacker.t = 0.9f; attacker.hurtT = 0.9f; attacker.vx = dx * 4f; attacker.vz = dz * 4f; attacker.ab = null }
                return false
            }
            sfx.play("block"); spark(p.x + dx, 1.4f, p.z + dz, 0xcccccc); p.vx = -dx * 3f; p.vz = -dz * 3f; p.hp -= dmg * 0.15f * (1 - 0.25f * gl); shake = 3f; checkDead(); return false
        }
        p.sp = null; p.hp -= dmg; p.hurtT = 0.35f; p.inv = 0.7f; p.st = "hurt"; p.atkT = 0f; p.stage = 0; p.dashT = 0f; bossHit = true
        p.vx = -dx * 7f; p.vz = -dz * 7f; p.vy = 4f; p.ground = false; shake = 12f; hitStop = 0.07f; sfx.play("hurt"); buzz(70)
        burst(p.x, 1.3f, p.z, 0xff3b3b, 16, 5f, 1f); combo = 0; comboT = 0f; checkDead(); return true
    }
    private fun checkDead() {
        if (training && god && p.hp <= 0f) p.hp = 1f
        if (p.hp <= 0f && p.alive && hasGear("phoenix") && !phoenixUsed && !training) {
            phoenixUsed = true; p.hp = p.maxHp * 0.5f; p.inv = 2.5f; p.hurtT = 0f; p.st = "idle"; flash = 1f; shake = 14f; sfx.play("special"); toast("PHOENIX CHARM — you rise again!")
            floater(p.x, 3.2f, p.z, "REBORN", 0xff8a4a, 28f); burst(p.x, 1.2f, p.z, 0xff8a4a, 40, 9f, 3f); return
        }
        if (p.hp <= 0f && p.alive) { p.hp = 0f; p.alive = false; p.st = "dead"; p.t = 0f; p.fade = 0f; p.sp = null; gameOver() }
    }

    // ----- energy: every move costs some, it refills when you stop spending -----
    val maxEnergy get() = 100f + 25f * pk("energy") + 10f * profile.upgrade("breath") + (if (hasGear("orb")) 40f else 0f)
    private fun spend(n: Float): Boolean {
        if (training && inf) return true
        if (p.energy < n) { if (p.lowFlash <= 0f) { floater(p.x, 3.1f, p.z, "NO ENERGY", 0xff8a6a, 16f); sfx.play("warn") }; p.lowFlash = 0.6f; return false }
        p.energy -= n; p.energyDelay = 0.7f; return true
    }

    // ----- input helpers -----
    private fun moveVec(): FloatArray {
        var ix = ctl.stickX; var iz = ctl.stickY
        val m = hypot(ix, iz); if (m > 1f) { ix /= m; iz /= m }
        val fx = -sin(camYaw); val fz = -cos(camYaw); val rx = cos(camYaw); val rz = -sin(camYaw)
        return floatArrayOf(rx * ix + fx * iz, rz * ix + fz * iz, min(1f, m))
    }
    private fun specialDir(): String? {
        if (p.skillT > 0f) {
            var d = "cres"; val m = hypot(ctl.stickX, ctl.stickY)
            if (m > 0.35f) d = if (abs(ctl.stickX) > abs(ctl.stickY)) (if (ctl.stickX < 0) "step" else "cres") else (if (ctl.stickY > 0) "rise" else "sweep")
            return d
        }
        return null
    }

    // ----- update -----
    fun update(dt: Float) {
        time += dt
        if (state == "over") overT += dt
        if (state == "play") { updatePlayer(dt) } else { p.t += dt; p.vx *= 0.9f; p.vz *= 0.9f; p.x += p.vx * dt; p.z += p.vz * dt; p.vy -= 28 * dt; p.y = max(0f, p.y + p.vy * dt); p.fade = min(0.5f, p.t * 0.2f) }
        fovKick += (0f - fovKick) * min(1f, dt * 7f); comboPulse = max(0f, comboPulse - dt * 4f); cine = max(0f, cine - dt)
        run { val fast = p.dashT > 0f || (p.sp != null && (p.sp!!.type == "cres" || p.sp!!.type == "step")); if (fast) { ghostT -= dt; if (ghostT <= 0f) { ghostT = 0.05f; wantGhost = true } }
            if (state == "play" && p.st == "run" && p.ground && hypot(p.vx, p.vz) > 3f) { dustT -= dt; if (dustT <= 0f) { dustT = 0.11f; repeat(2) { parts.add(Part(p.x + rnd(-0.2f, 0.2f), 0.08f, p.z + rnd(-0.2f, 0.2f), rnd(-0.6f, 0.6f), rnd(0.4f, 1.1f), rnd(-0.6f, 0.6f), 0.45f, 0xb8b0c8, -1.5f)) } } } }
        for (r in ribbon) r[6] -= dt; ribbon.removeAll { it[6] <= 0f }
        updateGems(dt); runPending(dt); if (mode == "tutorial") updateTutorial(dt); updateSpawning(dt); updateEnemies(dt); updatePickups(dt)
        enemies.removeAll { it.dead && it.fade > 1f }
        // projectiles
        val pit = projs.iterator()
        while (pit.hasNext()) {
            val s = pit.next(); s.x += s.vx * dt; s.z += s.vz * dt; s.spin += dt * 25f; s.life -= dt
            if (s.player) {
                for (e in enemies.toList()) if (!e.dead && e !== s.last && hyp(e.x - s.x, e.z - s.z) < e.r + 0.45f && s.y > e.y && s.y < e.y + 2.2f * e.T.scale) {
                    val d = hypot(s.vx, s.vz); damageEnemy(e, 1f, s.vx / d, s.vz / d, 2f); s.life = 0f; sfx.play("hit"); hitStop = 0.03f
                    if (s.bounces > 0) { var nx: Enemy? = null; var bd = 12f; for (o in enemies) if (o !== e && !o.dead) { val dd = hyp(o.x - e.x, o.z - e.z); if (dd < bd) { bd = dd; nx = o } }
                        if (nx != null) { val a = atan2(nx.x - e.x, nx.z - e.z); projs.add(Proj(true, e.x, s.y, e.z, sin(a) * 24f, cos(a) * 24f, 1f, 1f, 0xffe9a0).also { it.bounces = s.bounces - 1; it.last = e }) } }
                    break }
                damageProps(s.x, s.z, 0.5f)
            } else if (state == "play" && p.alive && hyp(p.x - s.x, p.z - s.z) < s.r && s.y > p.y && s.y < p.y + 2f) { hurtPlayer(s.dmg, s.x - s.vx * 0.1f, s.z - s.vz * 0.1f); s.life = 0f }
            if (hyp(s.x, s.z) > arena + 6f || hitsCollider(s.x, s.z, 0.25f)) s.life = 0f
        }
        projs.removeAll { it.life <= 0f }
        updateParts(dt); floaters.forEach { it.y += 1.2f * dt; it.life -= dt }; floaters.removeAll { it.life <= 0f }
        updateHazards(dt)
        trails.forEach { it.life -= dt }; trails.removeAll { it.life <= 0f }; decals.forEach { it.life -= dt }; decals.removeAll { it.life <= 0f }
        shake = max(0f, shake - dt * 30f); banner -= dt; darken = max(0f, darken - dt); flash = max(0f, flash - dt * 3f)
        if (comboT > 0f) { comboT -= dt; if (comboT <= 0f) combo = 0 }
    }
    private fun updateParts(dt: Float) {
        for (q in parts) { q.life -= dt; q.vy += q.g * dt; q.x += q.vx * dt; q.y += q.vy * dt; q.z += q.vz * dt; q.vx *= 0.97f; q.vz *= 0.97f; if (q.y < 0.05f) { q.y = 0.05f; q.vy *= -0.3f } }
        parts.removeAll { it.life <= 0f }
    }
    private fun updateSpawning(dt: Float) {
        if (state != "play" || training) return
        val nAlive = enemies.count { !it.dead }
        if (mode == "survival") {
            surviveT += dt; val lvl = 1 + (surviveT / 20f).toInt()
            if (lvl != wave) { wave = lvl; floater(p.x, 3.4f, p.z, "DANGER LEVEL $wave", 0xff8a6a, 20f); if (wave >= 5) unlock("wave5"); if (wave >= 10) unlock("wave10") }
            music.wave = wave; spawnT -= dt; val cap = min(10, 4 + wave / 2)
            if (spawnT <= 0f && nAlive < cap) { val r = R(); spawnEnemy(if (r < 0.40f) "grunt" else if (r < 0.62f) "fast" else if (r < 0.74f && wave >= 6) "ronin" else if (r < 0.84f && wave >= 8) "shade" else if (r < 0.90f && wave >= 12) "jugg" else (if (wave >= 4) "brute" else "grunt")); spawnT = max(0.5f, 2.4f - surviveT * 0.012f) }
            nextBossT -= dt
            if (nextBossT <= 0f && enemies.none { it.T.boss && !it.dead }) { curTier = bossIdx / BOSS_ORDER.size; val t = BOSS_ORDER[bossIdx % BOSS_ORDER.size]; bossIdx++; bannerText = "BOSS — " + TYPES[t]!!.name; bannerSub = BOSS_LORE[t] ?: ""; banner = 2.4f; sfx.bossIn(t); cine = 2.6f; spawnEnemy(t); nextBossT = 100f }
            perkT -= dt; if (perkT <= 0f) { perkT = 55f; openPerks(null) }
            return
        }
        music.wave = wave
        if (spawnQ.isNotEmpty()) { spawnT -= dt; if (spawnT <= 0f && nAlive < min(9, 5 + wave / 3)) { spawnEnemy(spawnQ.removeAt(0)); spawnT = rq(0.8f, 2f) } }
        else if (nAlive == 0 && banner <= 0f && screen == null) waveCleared()
    }

    private fun updatePlayer(dt: Float) {
        val pl = p
        for (k in pl.spCd.keys.toList()) pl.spCd[k] = pl.spCd[k]!! - dt
        if (training && god) pl.hp = pl.maxHp
        val maxAmmo = 5 + 2 * pk("stars") + (if (hasGear("pouch")) 3 else 0); if (training && inf) { pl.meter = 100f; pl.ammo = maxAmmo }
        pl.lowFlash = max(0f, pl.lowFlash - dt)
        if (training && inf) pl.energy = maxEnergy
        if (pl.energyDelay > 0f) pl.energyDelay -= dt else pl.energy = min(maxEnergy, pl.energy + 24f * (1 + 0.3f * pk("energy")) * dt)
        pl.energy = min(pl.energy, maxEnergy)
        pl.dashCd -= dt; pl.inv -= dt; pl.starCd -= dt; pl.buf -= dt; pl.comboWin -= dt; pl.slowT = max(0f, pl.slowT - dt); pl.skillT = max(0f, pl.skillT - dt)
        if (pl.ammo < maxAmmo) { pl.ammoT += dt * (1 + 0.4f * pk("stars")); if (pl.ammoT > 2f) { pl.ammo++; pl.ammoT = 0f } }
        if (ctl.press.remove("skill")) { pl.skillT = 0.35f; ctl.press.add("attack") }
        val iv = moveVec(); val W_ = weapon(pl.weapon)
        if (ctl.press.contains("attack")) pl.buf = 0.28f
        pl.sneak = false
        if (pl.hurtT > 0f) { pl.hurtT -= dt; if (pl.hurtT <= 0f) pl.st = "idle" }
        else if (pl.specT > 0f) { pl.specT -= dt; pl.vx = 0f; pl.vz = 0f }
        else {
            if (ctl.press.contains("dash") && pl.dashCd <= 0f && pl.dashT <= 0f && spend(20f)) {
                val dl = pk("dashm"); pl.dashT = 0.2f; pl.dashCd = 0.7f * 0.7f.pow(dl); pl.inv = max(pl.inv, 0.28f + 0.06f * dl); pl.atkT = 0f; pl.sp = null; pl.st = "dash"
                if (iv[2] > 0.1f) { pl.dx = iv[0] / iv[2]; pl.dz = iv[1] / iv[2] } else { pl.dx = sin(pl.face); pl.dz = cos(pl.face) }
                pl.face = atan2(pl.dx, pl.dz); evDash++; fovKick = 9f; sfx.play("dash"); burst(pl.x, 0.6f, pl.z, 0x6a5acd, 8, 3f)
            }
            if (pl.dashT > 0f) { pl.dashT -= dt; pl.vx = pl.dx * 17f; pl.vz = pl.dz * 17f; if (pl.dashT <= 0f) pl.st = "idle" }
            else if (pl.sp != null) updateSpecial(dt)
            else if (pl.atkT > 0f) {
                val prog = 1 - pl.atkT / pl.atkDur
                if (!pl.hitDone && prog >= 0.4f) { pl.hitDone = true; playerStrike() }
                pl.atkT -= dt; pl.vx *= 0.9f; pl.vz *= 0.9f; if (pl.atkT <= 0f) { pl.st = "idle"; pl.comboWin = 0.35f }
            } else {
                val was = pl.block; pl.block = ctl.isHeld("block") && pl.ground && !modNoBlock && (pl.energy > 1f || (training && inf)); if (pl.block && !was) pl.blockT = 0f
                if (pl.block) {
                    pl.blockT += dt; if (!(training && inf)) { pl.energy = max(0f, pl.energy - 8f * dt); pl.energyDelay = 0.5f }; pl.vx *= 0.6f; pl.vz *= 0.6f; pl.st = "block"
                    nearestEnemy(7f)?.let { pl.face += angDiff(atan2(it.x - pl.x, it.z - pl.z), pl.face) * min(1f, dt * 10f) }
                } else {
                    pl.sneak = ctl.isHeld("sneak") && pl.ground
                    pl.st = if (pl.ground) (if (iv[2] > 0.1f) "run" else "idle") else "air"
                    val zn = zoneAt(pl.x, pl.z); val k = min(1f, dt * (if (pl.ground) (if (world.def.slippery) 4.5f else 14f) else 5f))
                    val spd = 6.4f * (1 + 0.1f * pk("fleet") + (if (hasGear("boots")) 0.12f else 0f)) * (if (pl.sneak) 0.5f else 1f) * (if (pl.slowT > 0f) 0.5f else 1f) * (if (zn == "water" && pl.ground) 0.6f else 1f)
                    if (zn == "water" && pl.ground && iv[2] > 0.1f && Rand.plainF() < dt * 9f) burst(pl.x, 0.15f, pl.z, 0xbfefff, 2, 2.5f, 1.5f)
                    pl.vx += (iv[0] * spd - pl.vx) * k; pl.vz += (iv[1] * spd - pl.vz) * k
                    if (iv[2] > 0.1f) pl.face += angDiff(atan2(iv[0], iv[1]), pl.face) * min(1f, dt * 14f)
                    if (ctl.press.contains("jump") && pl.ground && spend(8f)) { pl.vy = 10f; pl.ground = false; sfx.play("jump") }
                    val sd = if (pl.buf > 0f) specialDir() else null
                    if (pl.buf > 0f && sd != null && startSpecial(sd)) { /* directional special started */ }
                    else if (pl.buf > 0f && spend(5f)) {
                        val t = nearestEnemy(4.5f)
                        if (t != null) pl.face = atan2(t.x - pl.x, t.z - pl.z) else if (iv[2] > 0.1f) pl.face = atan2(iv[0], iv[1])
                        pl.stage = if (pl.comboWin > 0f) (pl.stage % 3) + 1 else 1; pl.atkDur = (if (pl.stage == 3) 0.42f else 0.28f) * W_.dur * 0.88f.pow(pk("swift")); pl.atkT = pl.atkDur; pl.hitDone = false; pl.buf = 0f; pl.st = "attack"
                        val lunge = if (pl.stage == 3) 7f else 4.5f; pl.vx = sin(pl.face) * lunge; pl.vz = cos(pl.face) * lunge; sfx.play("swing")
                        trails.add(Trail(pl.x, pl.y + 1.1f, pl.z, pl.face, pl.stage, sword()?.color ?: 0xcfc8ff))
                    }
                    if (ctl.press.contains("star") && pl.ammo > 0 && pl.starCd <= 0f && spend(8f)) {
                        pl.ammo--; evStar++; pl.starCd = 0.3f; sfx.play("star")
                        val t = nearestEnemy(30f); var yaw = pl.face
                        if (t != null) { val a = atan2(t.x - pl.x, t.z - pl.z); if (abs(angDiff(a, pl.face)) < 1f) yaw = a }
                        pl.face = yaw; projs.add(Proj(true, pl.x + sin(yaw) * 0.6f, pl.y + 1.3f, pl.z + cos(yaw) * 0.6f, sin(yaw) * 24f, cos(yaw) * 24f, 1.5f, 1f, 0xcfd8ff).also { it.bounces = pk("ricochet") })
                    }
                    if (ctl.press.contains("special") && pl.meter >= 100f) specialMove()
                }
            }
        }
        if (pl.st != "block") pl.block = false
        ctl.press.clear()
        val y0 = pl.y; pl.vy -= 28f * dt; pl.x += pl.vx * dt; pl.z += pl.vz * dt; pl.y += pl.vy * dt
        val gy = groundAt(pl.x, pl.z, y0)
        if (pl.y <= gy) { if (!pl.ground && pl.vy < -8f) { sfx.play("land"); burst(pl.x, gy + 0.1f, pl.z, 0xb8b0c8, 14, 4f, 0.5f) }; pl.y = gy; pl.vy = 0f; pl.ground = true } else if (pl.ground && pl.y > gy + 0.05f) pl.ground = false
        clampArena(pl, arena); resolveCollide(pl)
        if (pl.dashT > 0f) burst(pl.x, rnd(0.2f, 1.8f), pl.z, 0x7d6bff, 1, 0.5f)
        pl.run += dt * (6 + hypot(pl.vx, pl.vz) * 1.4f) * (if (pl.st == "run") 1f else 0f)
    }

    private val SPD = mapOf("rise" to Triple("RISING DRAGON", 1.3f, 0.45f), "sweep" to Triple("GROUND SWEEP", 1.1f, 0.45f), "step" to Triple("SHADOW STEP", 2.0f, 0.4f), "cres" to Triple("CRESCENT DASH", 1.3f, 0.3f))
    fun spellCd(type: String) = SPD[type]!!.second * 0.75f.pow(pk("cooldown"))
    private fun startSpecial(type: String): Boolean {
        val d = SPD[type]!!; if ((p.spCd[type] ?: 0f) > 0f) return false
        if ((type == "rise" || type == "sweep") && !p.ground) return false
        val tgt = nearestEnemy(10f); if (type == "step" && tgt == null) return false
        if (!spend(25f)) return false
        p.spCd[type] = spellCd(type); p.sp = SpState(type, d.third, tgt); p.st = "special"; p.buf = 0f; p.atkT = 0f
        if (tgt != null && type != "sweep") p.face = atan2(tgt.x - p.x, tgt.z - p.z)
        floater(p.x, 3.1f, p.z, d.first, 0xcfc8ff, 18f); sfx.play("swing")
        when (type) {
            "rise" -> { p.vy = 11f; p.ground = false; p.vx = sin(p.face) * 3f; p.vz = cos(p.face) * 3f; trails.add(Trail(p.x, p.y + 1.2f, p.z, p.face, 3, 0xffd77a)) }
            "sweep" -> trails.add(Trail(p.x, p.y + 0.5f, p.z, p.face, 3, 0xff9b6a))
            "step" -> { burst(p.x, 1.2f, p.z, 0x9b8cff, 16, 5f); p.x = tgt!!.x - sin(tgt.face) * 1.7f; p.z = tgt.z - cos(tgt.face) * 1.7f; clampArena(p, arena)
                p.face = atan2(tgt.x - p.x, tgt.z - p.z); p.inv = max(p.inv, 0.45f); p.vx = 0f; p.vz = 0f; burst(p.x, 1.2f, p.z, 0x9b8cff, 16, 5f); sfx.play("dash") }
            else -> { p.inv = max(p.inv, 0.32f); sfx.play("dash"); trails.add(Trail(p.x, p.y + 1.1f, p.z, p.face, 1, 0x77ddff)) }
        }
        evSpecial++; return true
    }
    private fun updateSpecial(dt: Float) {
        val s = p.sp!!; val k = s.t / s.dur; s.t += dt
        fun hitAll(r: Float, dmg: Float, kb: Float, launch: Float, stun: Float): Boolean {
            var any = false
            for (e in enemies.toList()) {
                if (e.dead || s.hit.contains(e)) continue
                val dx = e.x - p.x; val dz = e.z - p.z; val d = max(hyp(dx, dz), 0.001f)
                if (d < r + e.r && abs(e.y - p.y) < 2.6f) { s.hit.add(e); damageEnemy(e, dmg, dx / d, dz / d, kb, launch); if (stun > 0f && e.st == "hurt") { e.t = stun; e.hurtT = min(stun, 0.5f) }; any = true }
            }
            damageProps(p.x, p.z, r)
            if (any) { sfx.play("heavy"); hitStop = 0.09f; shake = max(shake, 9f) }; return any
        }
        when (s.type) {
            "rise" -> { p.vx *= 0.95f; p.vz *= 0.95f; if (!s.done && k >= 0.2f) { s.done = true; hitAll(3.2f, 3f, 3f, 10f, 0f) } }
            "sweep" -> { p.vx *= 0.8f; p.vz *= 0.8f; if (!s.done && k >= 0.3f) { s.done = true; hitAll(3.8f, 2f, 9f, 0f, 0.9f); burst(p.x, 0.2f, p.z, 0xff9b6a, 24, 8f) } }
            "step" -> { p.vx = 0f; p.vz = 0f
                if (!s.done && k >= 0.3f) { s.done = true; val e = s.target
                    if (e != null && !e.dead) { val dx = e.x - p.x; val dz = e.z - p.z; val d = max(hyp(dx, dz), 0.001f); val counter = e.st == "windup"
                        damageEnemy(e, if (counter) 5f else 3f, dx / d, dz / d, 6f, 3f); if (counter) floater(e.x, 3.4f, e.z, "COUNTER!", 0xffb84d, 22f)
                        trails.add(Trail(e.x, 1.2f, e.z, p.face, 2, 0x9b8cff)); sfx.play("heavy"); hitStop = 0.08f; shake = max(shake, 8f) } } }
            else -> { p.vx = sin(p.face) * 26f; p.vz = cos(p.face) * 26f; hitAll(1.9f, 2f, 7f, 3f, 0f); burst(p.x, rnd(0.3f, 1.6f), p.z, 0x77ddff, 1, 1f) }
        }
        if (s.t >= s.dur) { if (s.type == "cres") { p.vx *= 0.25f; p.vz *= 0.25f }; p.sp = null; p.st = "idle"; p.comboWin = 0.3f }
    }
    private fun specialMove() {
        p.meter = 0f; evShadow++; p.specT = 0.7f; p.inv = 1f; sfx.play("special"); darken = 1f; flash = 1f; shake = 18f; hitStop = 0.12f
        val targets = enemies.filter { !it.dead }.sortedBy { hyp(it.x - p.x, it.z - p.z) }
        for ((i, e) in targets.withIndex()) pending.add(Pending(0.12f + i * 0.11f) {
            if (state != "play" || e.dead) return@Pending
            val dx = e.x - p.x; val dz = e.z - p.z; val d = max(hyp(dx, dz), 0.001f)
            p.x = e.x - dx / d * 1.4f; p.z = e.z - dz / d * 1.4f; p.face = atan2(dx, dz)
            trails.add(Trail(e.x, 1.2f, e.z, p.face, 3, 0x9b8cff)); damageEnemy(e, 5f, dx / d, dz / d, 6f, 5f); burst(e.x, 1.3f, e.z, 0xb9adff, 22, 7f)
        })
        floater(p.x, 3f, p.z, "SHADOW STRIKE", 0xcfc8ff, 22f)
    }
    class Pending(var t: Float, val fn: () -> Unit)
    private val pending = ArrayList<Pending>()
    fun runPending(dt: Float) { val it = pending.iterator(); while (it.hasNext()) { val q = it.next(); q.t -= dt; if (q.t <= 0f) { it.remove(); q.fn() } } }

    // ----- boss abilities -----
    private fun updateHazards(dt: Float) {
        for (h in hazards) {
            h.t += dt
            if (!h.fired && h.t >= h.warn) {
                h.fired = true
                when (h.kind) {
                    "slam", "dive" -> { val n = if (h.kind == "dive") 16 else 28; for (i in 0 until n) { val a = i.toFloat() / n * TAU; burst(h.x + cos(a) * h.r * 0.9f, 0.2f, h.z + sin(a) * h.r * 0.9f, if (h.kind == "dive") 0xffe070 else 0xff9b6a, 1, 4f, 2f) }
                        sfx.play("heavy"); shake = max(shake, if (h.kind == "dive") 12f else 15f)
                        if (state == "play" && p.alive && hyp(p.x - h.x, p.z - h.z) < h.r + 0.3f && p.y < 0.9f) hurtPlayer(h.dmg, h.x, h.z, hazard = true) }
                    "frost" -> { for (i in 0 until 32) { val a = i / 32f * TAU; burst(h.x + cos(a) * h.r * 0.9f, 0.3f, h.z + sin(a) * h.r * 0.9f, 0xbfefff, 1, 4f, 3f) }
                        sfx.play("special"); shake = max(shake, 10f)
                        if (state == "play" && p.alive && hyp(p.x - h.x, p.z - h.z) < h.r && p.y < 1.5f && p.inv <= 0f) { hurtPlayer(h.dmg, h.x, h.z, hazard = true); p.slowT = 2.5f; floater(p.x, 3f, p.z, "FROZEN — slowed", 0x9fe6ff, 16f) } }
                    "bolt" -> { burst(h.x, 0.6f, h.z, 0x99e6ff, 14, 6f, 3f); sfx.play("special"); shake = max(shake, 8f)
                        if (state == "play" && p.alive && hyp(p.x - h.x, p.z - h.z) < h.r && p.y < 3f) hurtPlayer(h.dmg, h.x, h.z, hazard = true) }
                }
            }
        }
        hazards.removeAll { it.t >= it.warn + 0.3f }
    }
    private fun pickAbility(e: Enemy, d: Float): String? {
        val list = e.T.ab
        if (list.contains("slam")) return if (d < 10f) "slam" else null
        if (list.contains("blink")) return if (d > 3.2f) "blink" else null
        if (list.contains("wave")) return if (d > 4.5f) "wave" else null
        if (list.contains("charge")) return if (d > 5f) "charge" else null
        if (list.contains("fan")) { val a = list[e.abIdx % list.size]; return if (a == "fan" && d < 4f) "dive" else a }
        if (list.contains("nova")) { val a = list[e.abIdx % list.size]; return if (a == "nova" && d > 8f) "shards" else a }
        val a = list[e.abIdx % list.size]
        if (a == "summon" && enemies.count { !it.T.boss && !it.dead } >= 4) { e.abIdx++; return "lightning" }
        return a
    }
    private fun startAbility(e: Enemy, a: String) {
        e.st = "windup"; e.ab = a; e.shoot = false; e.hitDone = false; e.abIdx++
        when (a) {
            "slam" -> { e.t = 0.95f * max(0.7f, e.windMul); hazards.add(Hazard("slam", e.x, e.z, 6.5f, e.t, 26f * e.dmgMul)); sfx.play("warn"); floater(e.x, 4.2f, e.z, "SLAM — JUMP!", 0xff8a6a, 20f) }
            "blink" -> { e.t = 0.35f; burst(e.x, 1.2f, e.z, 0xb04aff, 18, 5f); sfx.play("dash") }
            "wave" -> { e.t = 0.8f * e.windMul; sfx.play("warn") }
            "lightning" -> { e.t = 0.7f; sfx.play("warn"); floater(e.x, 4f, e.z, "LIGHTNING!", 0x9fe6ff, 20f)
                val n = if (e.phase2) 6 else 4; hazards.add(Hazard("bolt", p.x, p.z, 2.1f, 1.1f, 20f * e.dmgMul))
                repeat(n) { val a2 = rnd(0f, TAU); val r = rnd(2.5f, 7f); var qx = p.x + cos(a2) * r; var qz = p.z + sin(a2) * r; val dd = hyp(qx, qz); if (dd > arena - 1) { qx *= (arena - 1) / dd; qz *= (arena - 1) / dd }
                    hazards.add(Hazard("bolt", qx, qz, 2.1f, rnd(1.1f, 1.7f), 20f * e.dmgMul)) } }
            "summon" -> { e.t = 0.8f; sfx.play("boss"); burst(e.x, 1.5f, e.z, 0xffd24a, 24, 6f, 2f) }
            "fan" -> { e.t = 0.6f * e.windMul; sfx.play("warn"); floater(e.x, 4f, e.z, "FEATHERS!", 0xffffff, 18f) }
            "dive" -> { e.t = 1f; e.diveX = p.x; e.diveZ = p.z; hazards.add(Hazard("dive", p.x, p.z, 2.4f, e.t, 22f * e.dmgMul)); sfx.play("warn"); floater(e.x, 5f, e.z, "DIVE — JUMP!", 0xffd24a, 20f) }
            "nova" -> { e.t = 0.95f; hazards.add(Hazard("frost", e.x, e.z, 5.6f, e.t, 16f * e.dmgMul)); sfx.play("warn"); floater(e.x, 4.2f, e.z, "FROST NOVA — RUN!", 0x9fe6ff, 20f) }
            "shards" -> { e.t = 0.7f; sfx.play("warn"); floater(e.x, 4f, e.z, "ICE SHARDS — JUMP!", 0x9fe6ff, 18f) }
            "charge" -> { e.cdx = p.x - e.x; e.cdz = p.z - e.z; e.t = 0.9f; hazards.add(Hazard("line", e.x, e.z, 1.3f, e.t, 0f, atan2(e.cdx, e.cdz))); sfx.play("warn"); floater(e.x, 4.2f, e.z, "CHARGE — SIDESTEP!", 0xff9a6a, 20f) }
        }
    }
    private fun finishAbility(e: Enemy) {
        val a = e.ab; e.ab = null; e.abCd = max(1.8f, (if (e.T.abCd > 0f) e.T.abCd else 4f) * e.cdMul)
        fun shot(ang: Float, speed: Float, dmg: Float, color: Int, y: Float = 1.2f, off: Float = 1.2f) { projs.add(Proj(false, e.x + sin(ang) * off, y, e.z + cos(ang) * off, sin(ang) * speed, cos(ang) * speed, 3f, dmg, color)) }
        when (a) {
            "blink" -> { burst(e.x, 1.2f, e.z, 0xb04aff, 14, 5f); e.x = p.x - sin(p.face) * 1.9f; e.z = p.z - cos(p.face) * 1.9f; clampArena(e, arena + 1f)
                e.face = atan2(p.x - e.x, p.z - e.z); burst(e.x, 1.2f, e.z, 0xb04aff, 14, 5f); sfx.play("warn"); e.st = "windup"; e.t = 0.25f; e.shoot = false; e.hitDone = false; return }
            "fan" -> { val base = atan2(p.x - e.x, p.z - e.z); for (i in -2..2) shot(base + i * 0.28f, 13f, 9f * e.dmgMul, 0xffffff); sfx.play("star"); sfx.play("swing"); e.st = "recover"; e.t = 0.6f; return }
            "dive" -> { e.x = e.diveX; e.z = e.diveZ; e.y = 0.3f; e.landT = 1.5f; e.expose = 1.5f; burst(e.x, 0.4f, e.z, 0xffe070, 24, 7f, 3f); floater(e.x, 3.4f, e.z, "EXPOSED!", 0xffd24a, 20f); e.st = "recover"; e.t = 1.4f; return }
            "nova" -> { e.st = "recover"; e.t = 0.9f; return }
            "shards" -> { val off = e.abIdx * 0.3f; for (i in 0 until 10) shot(i / 10f * TAU + off, 9f, 9f * e.dmgMul, 0x99e6ff, 1.2f, 1.3f); sfx.play("star"); e.st = "recover"; e.t = 0.7f; return }
            "charge" -> { e.st = "charge"; e.t = 0.9f; e.hitC.clear(); val l = max(hyp(e.cdx, e.cdz), 0.001f); e.cdx /= l; e.cdz /= l; sfx.play("dash"); return }
            "wave" -> { projs.add(Proj(false, e.x + sin(e.face) * 1.5f, 1.1f, e.z + cos(e.face) * 1.5f, sin(e.face) * 15f, cos(e.face) * 15f, 2.5f, 20f * e.dmgMul, 0x77ddff, 1.5f, true)); sfx.play("star"); sfx.play("swing") }
            "summon" -> { repeat(2) { var qx = e.x + rnd(-3f, 3f); var qz = e.z + rnd(-3f, 3f); val dd = hyp(qx, qz); if (dd > arena) { qx *= arena / dd; qz *= arena / dd }; spawnEnemy("grunt", qx, qz, true) }; floater(e.x, 4f, e.z, "REINFORCEMENTS!", 0xffd24a, 18f) }
        }
        e.st = "recover"; e.t = if (a == "slam") 0.9f else 0.6f
    }

    // ----- enemy AI -----
    private fun detects(e: Enemy): Boolean {
        val dx = p.x - e.x; val dz = p.z - e.z; val d = hyp(dx, dz); val spd = hypot(p.vx, p.vz)
        var range = 10f * (if (p.sneak) 0.5f else 1f) * (if (inLight(p.x, p.z)) 1f else 0.7f) * (if (spd < 0.5f) 0.7f else 1f) * (if (zoneAt(p.x, p.z) == "reeds") 0.45f else 1f)
        if (p.st == "attack" || p.st == "special" || p.st == "dash") range *= 1.6f
        if (d < 2.2f) return true
        return d < range && abs(angDiff(atan2(dx, dz), e.face)) < 1.15f && !losBlocked(e.x, e.z, p.x, p.z)
    }
    private fun updateEnemies(dt: Float) {
        for (e in enemies.toList()) {
            val T = e.T; e.cd -= dt; e.shootCd -= dt; e.hurtT -= dt; e.abCd -= dt
            if (T.boss && !e.phase2 && !e.dead && e.hp < e.maxHp * 0.5f) { e.phase2 = true; e.spd *= 1.2f; e.cdMul *= 0.75f; sfx.play("boss"); shake = 14f; floater(e.x, 3.6f * T.scale, e.z, "ENRAGED!", 0xff5a3a, 24f); burst(e.x, 1.5f, e.z, 0xff5a3a, 30, 8f, 2f) }
            e.vy -= 28f * dt; e.x += e.vx * dt; e.z += e.vz * dt; e.y += e.vy * dt
            if (e.y <= 0f) { e.y = 0f; e.vy = 0f; e.ground = true }
            e.expose -= dt
            if (T.flying && !e.dead) {
                val hy = if (e.landT > 0f) 0f else (if (e.ab == "dive") 3.6f else 1f + 0.25f * sin(time * 3f + e.seed)); e.landT -= dt
                e.vy = 0f; e.y += (hy - e.y) * min(1f, dt * (if (e.ab == "dive") 3f else 5f)); e.ground = e.y < 0.15f
            }
            if (e.dead) { e.t += dt; e.fade = e.t / 0.9f; e.vx *= 0.97f; e.vz *= 0.97f; continue }
            if (e.st == "walk" || e.st == "windup" || e.st == "recover") { val k = min(1f, dt * 10f); e.vx -= e.vx * k; e.vz -= e.vz * k }
            if (state != "play") { e.vx *= 0.9f; e.vz *= 0.9f; continue }
            val dx = p.x - e.x; val dz = p.z - e.z; val d = max(hyp(dx, dz), 0.001f); val toP = atan2(dx, dz)
            val attackers = enemies.count { it !== e && (it.st == "windup" || it.st == "strike") }
            if (e.type == "dummy") { e.face += angDiff(toP, e.face) * min(1f, dt * 4f); if (e.st == "hurt") { e.t -= dt; if (e.t <= 0f) e.st = "walk" }; e.vx *= 0.9f; e.vz *= 0.9f; continue }
            if (e.st == "hurt") { e.t -= dt; e.vx *= 0.9f; e.vz *= 0.9f; if (e.t <= 0f) { e.st = "walk"; e.cd = rnd(0.2f, 0.6f) }; continue }
            if (e.st == "stun") { e.t -= dt; e.vx *= 0.9f; e.vz *= 0.9f; if (e.t <= 0f) { e.st = "walk"; e.cd = rnd(0.4f, 0.8f) }; continue }
            if (e.unaware) {
                if (e.wait > 0f) { e.wait -= dt; e.face += sin(time * 1.3f + e.seed * 7f) * dt * 0.8f; if (e.wait <= 0f || !e.hasPt) { val a = rnd(0f, TAU); val r = rnd(2f, 12f); e.ptx = cos(a) * r; e.ptz = sin(a) * r; e.hasPt = true; e.wait = 0f } }
                else if (e.hasPt) { val ax = e.ptx - e.x; val az = e.ptz - e.z; val ad = max(hyp(ax, az), 0.001f); e.face += angDiff(atan2(ax, az), e.face) * min(1f, dt * 5f)
                    val sp = T.speed * 0.45f * e.spd; e.x += ax / ad * sp * dt; e.z += az / ad * sp * dt; e.vx = ax / ad * sp * 0.5f; e.vz = az / ad * sp * 0.5f; if (ad < 0.6f) e.wait = rnd(1f, 2.5f) }
                if (detects(e)) { e.unaware = false; floater(e.x, 3.2f * T.scale, e.z, "!", 0xffd24a, 28f); sfx.play("alert"); sfx.play("warn"); alertNear(e, 8f) }
                continue
            }
            when (e.st) {
                "walk" -> {
                    e.face += angDiff(toP, e.face) * min(1f, dt * 10f)
                    val want = if (e.hold && attackers >= 1) 5f else T.range - 0.5f; val sp = T.speed * e.spd * (if (zoneAt(e.x, e.z) == "water" && e.y < 0.5f) 0.65f else 1f)
                    val ux = dx / d; val uz = dz / d
                    if (d > want) { e.x += ux * sp * dt; e.z += uz * sp * dt; e.vx = ux * sp * 0.5f; e.vz = uz * sp * 0.5f }
                    else if (e.hold && attackers >= 1) { e.x += -uz * e.orbit * sp * 0.6f * dt; e.z += ux * e.orbit * sp * 0.6f * dt }
                    else if (d < want - 1) { e.x -= ux * sp * 0.5f * dt; e.z -= uz * sp * 0.5f * dt }
                    if (e.type == "fast" && e.ground && d < 6f && Rand.plainF() < dt * 0.8f) { e.vy = 7f; e.ground = false }
                    val abil = if (T.ab.isNotEmpty() && e.abCd <= 0f) pickAbility(e, d) else null
                    if (abil != null) startAbility(e, abil)
                    else if ((e.type == "boss" || e.ranged) && d > 8f && e.shootCd <= 0f) { e.st = "windup"; e.t = 0.5f * e.windMul; e.shoot = true; e.shootCd = rnd(3f, 5f) * (if (e.ranged) 1f else e.cdMul) }
                    else if (d < T.range + 0.4f && e.cd <= 0f && attackers < (if (T.boss) 3 else 2) + min(2, wave / 5) && p.alive) { e.st = "windup"; e.t = T.wind * e.windMul; e.shoot = false; e.hitDone = false; sfx.play("warn") }
                }
                "windup" -> {
                    e.t -= dt; e.face += angDiff(toP, e.face) * min(1f, dt * 8f)
                    if (e.t <= 0f) {
                        if (e.ab != null) finishAbility(e)
                        else if (e.shoot) {
                            val n = if (e.type == "boss") 1 else 0
                            for (i in -n..n) { val a = toP + i * 0.2f; projs.add(Proj(false, e.x + sin(a) * 1.2f, 1.5f * T.scale, e.z + cos(a) * 1.2f, sin(a) * (12f + wave * 0.35f), cos(a) * (12f + wave * 0.35f), 3f, 10f * e.dmgMul, 0xff8a6a)) }
                            sfx.play("star"); e.st = "recover"; e.t = 0.6f
                        } else { e.st = "strike"; e.t = 0.14f; sfx.play("swing"); e.x += sin(e.face) * 0.5f; e.z += cos(e.face) * 0.5f; e.hitDone = false }
                    }
                }
                "strike" -> {
                    e.t -= dt
                    if (!e.hitDone) { e.hitDone = true; val fx = sin(e.face); val fz = cos(e.face)
                        if (p.alive && d < T.range + 0.7f && (dx * fx + dz * fz) / d > 0.1f && abs(p.y - e.y) < 1.8f) hurtPlayer(T.dmg * e.dmgMul, e.x, e.z, attacker = e) }
                    if (e.t <= 0f) {
                        if (!e.chained && Rand.plainF() < e.chain) { e.chained = true; e.st = "windup"; e.t = 0.2f + 0.1f * e.windMul; e.shoot = false; e.hitDone = false }
                        else { e.chained = false; e.st = "recover"; e.t = (if (T.boss) 0.55f else 0.45f) * max(0.6f, e.windMul) }
                    }
                }
                "charge" -> {
                    e.t -= dt; val sp = 19f * e.spd; e.x += e.cdx * sp * dt; e.z += e.cdz * sp * dt; e.vx = e.cdx * sp * 0.3f; e.vz = e.cdz * sp * 0.3f; e.face = atan2(e.cdx, e.cdz)
                    if (Rand.plainF() < 0.6f) burst(e.x, 0.3f, e.z, 0xff6a3a, 1, 3f)
                    if (p.alive && !e.hitC.contains(p) && hyp(p.x - e.x, p.z - e.z) < 1.7f && abs(p.y - e.y) < 1.8f) { e.hitC.add(p); hurtPlayer(T.dmg * 1.2f * e.dmgMul, e.x, e.z, attacker = e) }
                    if (hyp(e.x, e.z) > arena + 0.8f) { clampArena(e, arena + 0.8f); e.st = "stun"; e.t = 2.2f; e.expose = 2.2f; shake = 18f; sfx.play("heavy"); burst(e.x, 1.2f, e.z, 0xffb070, 30, 8f, 3f); floater(e.x, 4f, e.z, "WALL SMASH! EXPOSED", 0xffd24a, 22f) }
                    else if (e.t <= 0f) { e.st = "recover"; e.t = 0.8f }
                }
                "recover" -> { e.t -= dt; if (e.t <= 0f) { e.st = "walk"; e.cd = rnd(T.cd0, T.cd1) * e.cdMul } }
            }
        }
        // keep bodies apart
        val all = ArrayList<Ent>(); for (e in enemies) if (!e.dead) all.add(e); if (state == "play" && p.alive) all.add(p)
        for (i in all.indices) for (j in i + 1 until all.size) {
            val a = all[i]; val b = all[j]; val dx = b.x - a.x; val dz = b.z - a.z; val d = hyp(dx, dz); val min = (a.r + b.r) * 1.2f
            if (d > 0.001f && d < min) { val k = (min - d) / 2 / d; a.x -= dx * k; a.z -= dz * k; b.x += dx * k; b.z += dz * k }
        }
        for (e in all) { clampArena(e, if (e is Enemy) arena + 2.5f else arena); if (!(e is Enemy && e.T.flying && e.y > 1.5f)) resolveCollide(e) }
    }

    // ----- gems -----
    /** Drops [total] gems worth in up to 6 pieces; they pop out, then fly to you when you get close. */
    fun dropGems(x: Float, z: Float, total: Int) {
        val n = min(total, 6); var left = total
        for (i in 0 until n) {
            val v = if (i == n - 1) left else max(1, total / n); left -= v
            val a = rnd(0f, TAU); val s = rnd(1.5f, 3.5f); gems.add(Gem(x, 0.6f, z, v).also { it.vx = cos(a) * s; it.vz = sin(a) * s; it.vy = rnd(4f, 6.5f) })
        }
    }
    private fun updateGems(dt: Float) {
        val it = gems.iterator()
        while (it.hasNext()) {
            val q = it.next(); q.t += dt; q.life -= dt
            val d = hyp(p.x - q.x, p.z - q.z)
            if (p.alive && state == "play" && d < 4.5f) { val sp = 6f + (4.5f - d) * 4f; q.vx += (p.x - q.x) / max(d, 0.1f) * sp * dt * 6f; q.vz += (p.z - q.z) / max(d, 0.1f) * sp * dt * 6f; q.vy += (p.y + 0.9f - q.y) * dt * 6f }
            else { q.vy -= 22f * dt; if (q.y <= 0.35f) { q.y = 0.35f; q.vy = if (q.vy < -2f) -q.vy * 0.4f else 0f; q.vx *= 0.8f; q.vz *= 0.8f } }
            q.vx *= 0.96f; q.vz *= 0.96f; q.x += q.vx * dt; q.y += q.vy * dt; q.z += q.vz * dt
            if (p.alive && d < 0.95f && state == "play") { profile.gems += q.value; runGems += q.value; sfx.play("gem"); burst(q.x, q.y, q.z, 0x6ae6ff, 6, 3f, 1f); it.remove(); continue }
            if (q.life <= 0f) it.remove()
        }
    }

    // ----- tutorial -----
    private val evNow get() = intArrayOf(evHits, evStage3, evDash, evStar, evParry, evSpecial, evStealth, evShadow)
    private fun tutInit() { tutStep = 0; tutComplete = false; tutMove = 0f; tutCam = 0f; tutLastCam = camYaw; tutLx = p.x; tutLz = p.z; tutDelay = 0f; god = true; inf = true; tutSetup() }
    private fun tutSetup() {
        enemies.clear(); projs.clear(); hazards.clear(); val e = evNow; for (i in e.indices) tutBase[i] = e[i]; tutMove = 0f; tutCam = 0f; tutLastCam = camYaw
        when (TUT_STEPS.getOrNull(tutStep)?.id) {
            "shadow" -> { p.meter = 100f; trainSpawn("dummy"); trainSpawn("dummy") }
            "stealth" -> tutSpawnUnaware()
            "parry" -> trainSpawn("grunt")
            "slash", "combo", "star", "skill" -> trainSpawn("dummy")
        }
    }
    private fun tutSpawnUnaware() {
        val a = rnd(-0.5f, 0.5f); val q = spawnEnemy("grunt", sin(a) * 6f, -2f + cos(a) * 3f, true)
        q.unaware = true; q.hasPt = true; q.ptx = q.x; q.ptz = q.z; q.wait = 99f; q.face = atan2(q.x - p.x, q.z - p.z)     // facing away: approach from behind
    }
    fun tutSkip() { if (mode == "tutorial" && !tutComplete) tutAdvance() }
    private fun tutAdvance() {
        tutStep++; if (tutStep >= TUT_STEPS.size) {
            tutComplete = true; enemies.clear(); sfx.play("wave")
            if (!profile.tutorialDone) { profile.tutorialDone = true; addXp(150, true); unlock("tutorial"); save() }
        } else tutSetup()
    }
    private fun updateTutorial(dt: Float) {
        if (tutComplete || state != "play") return
        p.hp = p.maxHp
        tutMove += hyp(p.x - tutLx, p.z - tutLz); tutLx = p.x; tutLz = p.z; tutCam += abs(angDiff(camYaw, tutLastCam)); tutLastCam = camYaw
        if (tutDelay > 0f) { tutDelay -= dt; if (tutDelay <= 0f) tutAdvance(); return }
        val s = TUT_STEPS[tutStep]; val e = evNow
        val done = when (s.id) {
            "move" -> tutMove >= 6f; "camera" -> tutCam >= 0.9f
            "slash" -> e[0] - tutBase[0] >= s.need; "combo" -> e[1] - tutBase[1] >= 1; "dash" -> e[2] - tutBase[2] >= 1; "star" -> e[3] - tutBase[3] >= 1
            "parry" -> e[4] - tutBase[4] >= 1; "skill" -> e[5] - tutBase[5] >= 1; "stealth" -> e[6] - tutBase[6] >= 1; else -> e[7] - tutBase[7] >= 1
        }
        if (done) { sfx.play("parry"); floater(p.x, 3.2f, p.z, "✓ " + s.title, 0x8fe38f, 24f); tutDelay = 1.3f; return }
        // keep something to practise on
        when (s.id) {
            "slash", "combo", "star", "skill" -> if (enemies.none { !it.dead }) trainSpawn("dummy")
            "parry" -> if (enemies.none { !it.dead }) trainSpawn("grunt")
            "stealth" -> if (enemies.none { !it.dead }) tutSpawnUnaware()
        }
    }

    // ----- training ground -----
    fun trainSpawn(type: String) {
        if (enemies.count { !it.dead } >= 10) return
        val a = p.face + rnd(-0.7f, 0.7f); val d = rnd(5.5f, 8f); var qx = p.x + sin(a) * d; var qz = p.z + cos(a) * d; val dd = hyp(qx, qz); if (dd > arena - 1) { qx *= (arena - 1) / dd; qz *= (arena - 1) / dd }
        spawnEnemy(type, qx, qz, true)
    }
    fun trainAction(id: String) {
        if (!training || state != "play" || paused || screen != null) return
        when (id) {
            "dummy", "grunt", "fast", "brute", "ronin", "shade", "jugg" -> trainSpawn(id)
            "boss" -> { val t = BOSS_ORDER[trainBoss++ % BOSS_ORDER.size]; trainSpawn(t); floater(p.x, 3f, p.z, TYPES[t]!!.name!!, 0xffcf3a, 18f) }
            "sneaker" -> { trainSpawn("grunt"); enemies.lastOrNull()?.let { it.unaware = true; it.ptx = it.x; it.ptz = it.z; it.hasPt = true; it.wait = 99f } }
            "clear" -> { enemies.clear(); projs.clear(); hazards.clear() }
            "lvlDown" -> { trainLevel = (trainLevel - 1).coerceIn(1, 20); wave = trainLevel }
            "lvlUp" -> { trainLevel = (trainLevel + 1).coerceIn(1, 20); wave = trainLevel }
            "god" -> god = !god; "inf" -> inf = !inf; "weapon" -> cycleWeapon()
            "perk" -> { for (x in PERKS) p.perks[x.id] = 3; p.maxHp = 160f; floater(p.x, 3f, p.z, "ALL PERKS MAXED", 0xffd77a, 18f) }
            "reset" -> { stats.hits = 0; stats.total = 0; stats.last = 0; stats.maxCombo = 0; stats.log.clear(); resetPlayer(); combo = 0 }
        }
    }
}
