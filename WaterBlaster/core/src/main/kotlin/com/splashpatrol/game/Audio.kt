package com.splashpatrol.game

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.audio.Music
import com.badlogic.gdx.audio.Sound

/** One-off sounds for things the screen notices, as opposed to the rules' [Sfx]. */
enum class Cue { CLICK, OVER, POUR, GEYSER, BUY, WAVE, BUBBLE, READY, REFILL, RAGE, STEP }

/** Loads and plays the effects and music, and runs the spray hiss while water is flowing. */
class Audio {
    private val names = Sfx.values().associateWith { it.name.lowercase() }
    private val effects = names.mapValues { load(it.value) }
    private val spray = load("spray")
    private val cues = Cue.values().associateWith { load(it.name.lowercase()) }
    private val tracks = listOf("menu", "play", "boss").associateWith {
        Gdx.audio.newMusic(Gdx.files.internal("sounds/music_$it.wav")).apply { isLooping = true; volume = 0.3f }
    }
    private var track: Music? = null
    private val wait = HashMap<Sfx, Float>()
    private var spraying = -1L

    var muted = false
        set(value) {
            field = value
            if (value) { stopSpray(); music(null) }
        }

    private fun load(name: String): Sound = Gdx.audio.newSound(Gdx.files.internal("sounds/$name.wav"))

    /** Plays queued effects, holding back ones that would repeat too fast to hear apart. */
    fun play(queue: MutableSet<Sfx>, dt: Float) {
        for (key in wait.keys) wait[key] = wait.getValue(key) - dt
        for (s in queue) {
            if (muted || wait.getOrDefault(s, 0f) > 0f) continue
            wait[s] = when (s) {
                Sfx.HIT -> 0.09f
                Sfx.LOCKED -> 0.6f
                else -> 0.05f
            }
            val pitch = if (s == Sfx.HIT) 0.85f + Math.random().toFloat() * 0.3f else 1f
            effects.getValue(s).play(if (s == Sfx.HIT) 0.45f else 0.8f, pitch, 0f)
        }
        queue.clear()
    }

    fun spray(on: Boolean) {
        if (on && !muted) {
            if (spraying == -1L) spraying = spray.loop(0.35f)
        } else stopSpray()
    }

    private fun stopSpray() {
        if (spraying != -1L) spray.stop(spraying)
        spraying = -1L
    }

    /** Switches the background loop to "menu", "play" or "boss"; null for quiet. */
    fun music(name: String?) {
        val next = if (muted) null else name?.let { tracks.getValue(it) }
        if (next === track) return
        track?.stop()
        track = next
        track?.play()
    }

    fun locked() { if (!muted) effects.getValue(Sfx.LOCKED).play(0.7f) }
    fun play(cue: Cue) { if (!muted) cues.getValue(cue).play(0.8f) }
    fun click() = play(Cue.CLICK)
    fun gameOver() = play(Cue.OVER)
    fun pour() = play(Cue.POUR)
    fun geyserStart() = play(Cue.GEYSER)

    fun dispose() {
        effects.values.forEach { it.dispose() }
        spray.dispose()
        cues.values.forEach { it.dispose() }
        tracks.values.forEach { it.dispose() }
    }
}
