// Configuración raíz del proyecto «Dónde aparqué».
// Para compilar: ./gradlew assembleDebug  (requiere JDK 17 y Android SDK 34)

pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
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
