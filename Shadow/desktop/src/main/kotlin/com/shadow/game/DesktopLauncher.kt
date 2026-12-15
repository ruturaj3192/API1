package com.shadow.game

import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration

fun main(args: Array<String>) {
    val cfg = Lwjgl3ApplicationConfiguration().apply {
        setTitle("SHADOW (desktop test build)"); setWindowedMode(1280, 600); useVsync(true); setForegroundFPS(60)
        if (System.getenv("SHADOW_BOT") != null) disableAudio(true)      // automated test runs have no sound card
    }
    Lwjgl3Application(ShadowGame(), cfg)
}
