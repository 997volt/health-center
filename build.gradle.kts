// Plugins are declared here and applied by the app module.
// AGP 9 has built-in Kotlin support, so no separate kotlin-android plugin is needed.
plugins {
    id("com.android.application") version "9.4.1" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.4.21" apply false
    id("com.google.devtools.ksp") version "2.3.12" apply false
}
