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
rootProject.name = "JARVIS"
include(":app")

// TEMP-DIAGNOSTIC (remove after the Android CI failure is identified):
// surface the real build failure as GitHub Actions annotations, which are
// readable via the API even when raw job logs are not.
gradle.buildFinished {
    var failure = it.failure
    var depth = 0
    while (failure != null && depth < 12) {
        val msg = (failure.javaClass.simpleName + ": " + (failure.message ?: "no message"))
            .replace("\n", " ").replace("\r", " ").take(900)
        println("::error::Build failure: $msg")
        failure = failure.cause
        depth++
    }
}
