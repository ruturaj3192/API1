plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

val gdxVersion = "1.12.1"
val natives: Configuration by configurations.creating

android {
    namespace = "com.shadow.game"
    compileSdk = 34
    defaultConfig {
        applicationId = "com.shadow.game"
        minSdk = 24
        targetSdk = 34
        versionCode = 1
        versionName = "1.0"
        ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a", "x86_64") }
    }
    sourceSets["main"].assets.srcDirs("../assets")
    sourceSets["main"].jniLibs.srcDirs("libs")
    buildTypes { release { isMinifyEnabled = false } }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
    packaging { jniLibs { useLegacyPackaging = true } }
}

dependencies {
    implementation(project(":core"))
    implementation("com.badlogicgames.gdx:gdx-backend-android:$gdxVersion")
    for (abi in listOf("armeabi-v7a", "arm64-v8a", "x86_64")) {
        natives("com.badlogicgames.gdx:gdx-platform:$gdxVersion:natives-$abi")
        natives("com.badlogicgames.gdx:gdx-freetype-platform:$gdxVersion:natives-$abi")
    }
}

// libGDX ships its native .so files inside jars; unpack them into android/libs/<abi>/ before every build.
tasks.register("copyAndroidNatives") {
    doFirst {
        for (f in natives.files) {
            val abi = f.name.substringAfter("natives-").substringBefore(".jar")
            val out = file("libs/$abi"); out.mkdirs()
            copy { from(zipTree(f)); into(out); include("*.so") }
        }
    }
}
tasks.matching { it.name.startsWith("merge") && it.name.endsWith("JniLibFolders") }.configureEach { dependsOn("copyAndroidNatives") }
