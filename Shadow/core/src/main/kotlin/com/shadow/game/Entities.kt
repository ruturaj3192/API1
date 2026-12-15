package com.shadow.game

open class Ent {
    var x = 0f; var y = 0f; var z = 0f; var vx = 0f; var vy = 0f; var vz = 0f; var face = 0f; var r = 0.5f
    var st = "idle"; var run = 0f; var ground = true; var seed = 0f; var hurtT = 0f; var inv = 0f; var t = 0f; var fade = 0f
    var shoot = false; var atkT = 0f; var atkDur = 0.3f; var stage = 0; var sneak = false; var ab: String? = null
    var sp: SpState? = null
    lateinit var rig: Rig
    var shadow: Prop3? = null
}

class SpState(val type: String, val dur: Float, val target: Enemy?) { var t = 0f; var done = false; val hit = HashSet<Enemy>() }

class Player : Ent() {
    var hp = 100f; var maxHp = 100f; var alive = true
    var hitDone = false; var comboWin = 0f; var buf = 0f; var dashT = 0f; var dashCd = 0f; var block = false; var blockT = 0f
    var ammo = 5; var ammoT = 0f; var starCd = 0f; var meter = 0f; var specT = 0f; var dx = 0f; var dz = -1f; var slowT = 0f
    var skillT = 0f
    var energy = 100f; var energyDelay = 0f; var lowFlash = 0f
    val spCd = HashMap<String, Float>()
    val perks = HashMap<String, Int>()
    var weapon = "katana"
    fun perk(id: String) = perks[id] ?: 0
}

class Enemy(val type: String, val T: EType) : Ent() {
    var hp = 1f; var maxHp = 1f
    var spd = 1f; var windMul = 1f; var cdMul = 1f; var dmgMul = 1f; var chain = 0f; var ranged = false
    var tier = 0; var name = ""
    var cd = 0f; var shootCd = 0f; var abCd = 0f; var abIdx = 0; var phase2 = false
    var hitDone = false; var hold = false; var orbit = 1f; var unaware = false
    var ptx = 0f; var ptz = 0f; var hasPt = false; var wait = 0f
    var musicAt = 0L; var expose = 0f; var landT = 0f
    var cdx = 0f; var cdz = 0f; var diveX = 0f; var diveZ = 0f; var chained = false
    val hitC = HashSet<Any>()
    val dead get() = st == "dead"
}

class Part(var x: Float, var y: Float, var z: Float, var vx: Float, var vy: Float, var vz: Float, var life: Float, var color: Int, val g: Float = -12f) { val max = life }
class Floater(val x: Float, var y: Float, val z: Float, val text: String, val color: Int, val size: Float) { var life = 1f }
class Proj(val player: Boolean, var x: Float, var y: Float, var z: Float, val vx: Float, val vz: Float, var life: Float, val dmg: Float, val color: Int, val r: Float = 0.7f, val big: Boolean = false) {
    var spin = 0f; var bounces = 0; var last: Enemy? = null; var inst: Prop3? = null
}
class Hazard(val kind: String, val x: Float, val z: Float, val r: Float, val warn: Float, val dmg: Float, val ang: Float = 0f) { var t = 0f; var fired = false; var inst: Prop3? = null }
class PropObj(val type: String, val x: Float, val z: Float) { val r = if (type == "barrel") 0.8f else 0.6f; var broken = false; var inst: Prop3? = null }
class Pickup(val x: Float, val z: Float, val weapon: String) { var t = 0f; var life = 22f; var inst: Prop3? = null }
class Trail(val x: Float, val y: Float, val z: Float, val yaw: Float, val stage: Int, val color: Int) { var life = 0.22f; var inst: Prop3? = null }
class Decal(val x: Float, val z: Float, val color: Int) { var life = 0.45f; var inst: Prop3? = null }
class Gem(var x: Float, var y: Float, var z: Float, val value: Int) { var vx = 0f; var vy = 0f; var vz = 0f; var life = 18f; var t = 0f; var inst: Prop3? = null }
class Toast(val text: String) { var life = 3.5f }
