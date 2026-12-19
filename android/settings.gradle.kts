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

// TEMP-DIAGNOSTIC (remove once green): surface task/build failures as CI annotations.
gradle.addListener(object : org.gradle.api.execution.TaskExecutionListener {
    override fun beforeExecute(task: org.gradle.api.Task) = Unit
    override fun afterExecute(task: org.gradle.api.Task, state: org.gradle.api.TaskState) {
        val failure = state.failure ?: return
        var current: Throwable? = failure
        var depth = 0
        while (current != null && depth < 6) {
            val msg = (current.javaClass.simpleName + ": " + (current.message ?: "no message"))
                .replace("\n", " ").replace("\r", " ").take(800)
            println("::error::Task ${task.path} failed: $msg")
            current = current.cause
            depth++
        }
    }
})
gradle.buildFinished {
    var failure = it.failure
    var depth = 0
    while (failure != null && depth < 6) {
        val msg = (failure.javaClass.simpleName + ": " + (failure.message ?: "no message"))
            .replace("\n", " ").replace("\r", " ").take(800)
        println("::error::Build failure: $msg")
        System.err.println("::error::Build failure: $msg")
        failure = failure.cause
        depth++
    }
}
