package com.splashpatrol.game

import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration

fun main(args: Array<String>) {
    val config = Lwjgl3ApplicationConfiguration().apply {
        setTitle("Splash Patrol")
        setWindowedMode(450, 800)
        setForegroundFPS(60)
    }
    Lwjgl3Application(SplashGame(demo = args.firstOrNull()), config)
}
