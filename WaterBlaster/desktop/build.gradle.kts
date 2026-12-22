plugins {
    id("org.jetbrains.kotlin.jvm")
    application
}

val gdxVersion = "1.12.1"
dependencies {
    implementation(project(":core"))
    implementation("com.badlogicgames.gdx:gdx-backend-lwjgl3:$gdxVersion")
    implementation("com.badlogicgames.gdx:gdx-platform:$gdxVersion:natives-desktop")
}
java { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }
application { mainClass.set("com.splashpatrol.game.DesktopLauncherKt") }
// Desktop build is only a development convenience (run/test the game on a computer); the real app is :android.
if (System.getProperty("os.name").lowercase().contains("mac")) application { applicationDefaultJvmArgs = listOf("-XstartOnFirstThread") }
tasks.named<JavaExec>("run") { isIgnoreExitValue = true; workingDir = rootProject.file("assets"); System.getProperty("save.dir")?.let { jvmArgs("-Duser.home=$it") } }
