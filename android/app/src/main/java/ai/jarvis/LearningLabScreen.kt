package ai.jarvis

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import ai.jarvis.data.remote.JarvisApi
import ai.jarvis.data.remote.LearningCourseResponse
import ai.jarvis.data.remote.LearningProgressRequest
import kotlinx.coroutines.launch

@Composable
fun LearningLabScreen(api: JarvisApi, onBack: () -> Unit) {
    val courses = remember { mutableStateListOf<LearningCourseResponse>() }
    val query = remember { mutableStateOf("") }
    val status = remember { mutableStateOf("Loading Learning Lab…") }
    val loading = remember { mutableStateOf(true) }
    val scope = rememberCoroutineScope()
    val uriHandler = LocalUriHandler.current

    fun refresh() {
        scope.launch {
            loading.value = true
            try {
                courses.clear()
                courses.addAll(api.learningCourses())
                status.value = "${courses.size} learning resources available"
            } catch (error: Exception) {
                status.value = "Backend connection failed: ${error.message?.take(120) ?: "check your connection"}"
            } finally {
                loading.value = false
            }
        }
    }

    LaunchedEffect(api) { refresh() }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton(onClick = onBack) { Text("← Home") }
            Text("JARVIS Learning Lab", style = MaterialTheme.typography.titleLarge)
        }
        Text("Amazon • Shopify • YouTube • Reselling • Freelancing • AI • SEO", style = MaterialTheme.typography.bodySmall)
        OutlinedTextField(
            value = query.value,
            onValueChange = { query.value = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Search courses or skills") },
            singleLine = true
        )
        Text(status.value, style = MaterialTheme.typography.bodySmall)
        if (loading.value) {
            Text("Loading resources…")
        } else {
            val filtered = courses.filter {
                val needle = query.value.trim().lowercase()
                needle.isBlank() || (it.title + " " + it.provider + " " + it.category + " " + it.description).lowercase().contains(needle)
            }
            Text("${filtered.size} results", style = MaterialTheme.typography.labelLarge)
            filtered.forEach { course ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(course.title, style = MaterialTheme.typography.titleMedium)
                        Text("${course.provider} • ${course.category} • ${course.pricing}", style = MaterialTheme.typography.labelSmall)
                        Text(course.description, style = MaterialTheme.typography.bodyMedium)
                        if (course.region_note.isNotBlank()) {
                            Text(course.region_note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = {
                                try { uriHandler.openUri(course.url) } catch (_: Exception) {
                                    status.value = "Could not open course link"
                                }
                            }) { Text("Open course") }
                            TextButton(onClick = {
                                scope.launch {
                                    try {
                                        api.updateLearningProgress(
                                            course.id,
                                            LearningProgressRequest(status = "in_progress", progress_percent = 1)
                                        )
                                        status.value = "Saved: ${course.title}"
                                    } catch (error: Exception) {
                                        status.value = "Could not save progress: ${error.message?.take(80) ?: "unknown error"}"
                                    }
                                }
                            }) { Text("Start") }
                            TextButton(onClick = {
                                scope.launch {
                                    try {
                                        api.updateLearningProgress(
                                            course.id,
                                            LearningProgressRequest(status = "completed", progress_percent = 100)
                                        )
                                        status.value = "Completed: ${course.title}"
                                    } catch (error: Exception) {
                                        status.value = "Could not save progress: ${error.message?.take(80) ?: "unknown error"}"
                                    }
                                }
                            }) { Text("Done") }
                        }
                    }
                }
            }
            if (filtered.isEmpty()) Text("No courses found. Try a different search.")
        }
        Spacer(Modifier.height(12.dp))
        TextButton(onClick = { refresh() }) { Text("Refresh courses") }
    }
}
