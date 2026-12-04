// Configuración raíz del proyecto «Dónde aparqué».
// Para compilar: ./gradlew assembleDebug  (requiere JDK 17 y Android SDK 34)

pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "0.10.0"
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "DondeAparque"
include(":app")
