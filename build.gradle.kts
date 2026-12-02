plugins {
    id("com.android.application") version "9.5.3" apply false
    // AGP 9 include il supporto Kotlin; qui fissiamo la versione di Kotlin e del compilatore Compose.
    id("org.jetbrains.kotlin.android") version "2.5.0" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.5.0" apply false
}
