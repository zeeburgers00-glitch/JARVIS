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
        System.err.println("::error::Build failure (stderr): $msg")
        failure = failure.cause
        depth++
    }
}
gradle.addListener(object : org.gradle.api.execution.TaskExecutionListener {
    override fun beforeExecute(task: org.gradle.api.Task) = Unit
    override fun afterExecute(task: org.gradle.api.Task, state: org.gradle.api.TaskState) {
        val failure = state.failure ?: return
        val msg = (failure.javaClass.simpleName + ": " + (failure.message ?: "no message"))
            .replace("\n", " ").replace("\r", " ").take(900)
        println("::error::Task ${task.path} failed: $msg")
        var cause = failure.cause
        var depth = 0
        while (cause != null && depth < 8) {
            val cmsg = (cause.javaClass.simpleName + ": " + (cause.message ?: "no message"))
                .replace("\n", " ").replace("\r", " ").take(900)
            println("::error::Task ${task.path} cause: $cmsg")
            cause = cause.cause
            depth++
        }
    }
})
