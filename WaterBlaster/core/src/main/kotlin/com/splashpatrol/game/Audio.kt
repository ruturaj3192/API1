package com.splashpatrol.game

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.audio.Sound

/** Loads and plays the effects, and runs the spray hiss while water is flowing. */
class Audio {
    private val names = Sfx.values().associateWith { it.name.lowercase() }
    private val effects = names.mapValues { load(it.value) }
    private val spray = load("spray")
    private val click = load("click")
    private val over = load("over")
    private val pour = load("pour")
    private val geyser = load("geyser")
    private val wait = HashMap<Sfx, Float>()
    private var spraying = -1L

    var muted = false
        set(value) {
            field = value
            if (value) stopSpray()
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

    fun locked() { if (!muted) effects.getValue(Sfx.LOCKED).play(0.7f) }
    fun click() { if (!muted) click.play(0.6f) }
    fun gameOver() { if (!muted) over.play(0.8f) }
    fun pour() { if (!muted) pour.play(0.9f) }
    fun geyserStart() { if (!muted) geyser.play(0.9f) }

    fun dispose() {
        effects.values.forEach { it.dispose() }
        spray.dispose()
        click.dispose()
        over.dispose()
        pour.dispose()
        geyser.dispose()
    }
}
