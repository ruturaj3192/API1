package com.shadow.game

import android.os.Bundle
import com.badlogic.gdx.backends.android.AndroidApplication
import com.badlogic.gdx.backends.android.AndroidApplicationConfiguration

class AndroidLauncher : AndroidApplication() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val config = AndroidApplicationConfiguration().apply {
            useImmersiveMode = true      // hide system bars
            useAccelerometer = false; useCompass = false
            numSamples = 2               // light anti-aliasing
        }
        initialize(ShadowGame(), config)
    }
}
