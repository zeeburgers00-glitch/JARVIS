package ai.jarvis

import ai.jarvis.data.local.MemoryKeyStore
import ai.jarvis.data.remote.JarvisApi
import ai.jarvis.data.remote.MemoryCreateRequest
import ai.jarvis.data.remote.MemoryRecordResponse
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun JarvisMemoryScreen(api: JarvisApi, keyStore: MemoryKeyStore, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    val records = remember { mutableStateListOf<MemoryRecordResponse>() }
    val title = remember { mutableStateOf("") }
    val body = remember { mutableStateOf("") }
    val query = remember { mutableStateOf("") }
    val status = remember { mutableStateOf("Memory private hai. Saved items load karne ke liye Refresh dabao.") }
    val busy = remember { mutableStateOf(false) }

    fun loadMemories(search: String? = null) {
        if (busy.value) return
        busy.value = true
        status.value = "Loading memories…"
        scope.launch {
            try {
                val key = withContext(Dispatchers.IO) { keyStore.getOrCreateKey() }
                val response = withContext(Dispatchers.IO) {
                    api.searchMemory(key, search?.takeIf { it.isNotBlank() }, 100)
                }
                records.clear()
                records.addAll(response.items)
                status.value = response.count.toString() + " memories loaded"
            } catch (exception: Exception) {
                status.value = "Load failed: " + (exception.message ?: "Check backend connection")
            } finally {
                busy.value = false
            }
        }
    }

    Column(
        modifier = Modifier.fillMaxSize()
            .background(Brush.linearGradient(listOf(Color(0xFF07101F), Color(0xFF111A31), Color(0xFF090D1A))))
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row {
            TextButton(onClick = onBack) { Text("< Wapas Home") }
            Text("Private Memory", style = MaterialTheme.typography.titleLarge, color = Color(0xFFF5FAFF))
        }
        Text(
            "Memory key Android Keystore se protected hai. Note: backend SQLite content abhi plaintext mein store karta hai.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall
        )
        OutlinedTextField(
            value = title.value,
            onValueChange = { title.value = it.take(160) },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Title") },
            singleLine = true
        )
        OutlinedTextField(
            value = body.value,
            onValueChange = { body.value = it.take(8000) },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Memory / note") },
            minLines = 3,
            maxLines = 6
        )
        TextButton(
            enabled = !busy.value && title.value.isNotBlank() && body.value.isNotBlank(),
            onClick = {
                busy.value = true
                status.value = "Saving memory…"
                scope.launch {
                    try {
                        val key = withContext(Dispatchers.IO) { keyStore.getOrCreateKey() }
                        withContext(Dispatchers.IO) {
                            api.createMemory(key, MemoryCreateRequest(title.value.trim(), body.value.trim(), "note"))
                        }
                        title.value = ""
                        body.value = ""
                        busy.value = false
                        status.value = "Memory saved"
                        loadMemories()
                    } catch (exception: Exception) {
                        busy.value = false
                        status.value = "Save failed: " + (exception.message ?: "Check backend connection")
                    }
                }
            }
        ) { Text("Save memory") }

        OutlinedTextField(
            value = query.value,
            onValueChange = { query.value = it.take(160) },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Search saved memories") },
            singleLine = true
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(enabled = !busy.value, onClick = { loadMemories(query.value) }) { Text("Search") }
            TextButton(enabled = !busy.value, onClick = { query.value = ""; loadMemories() }) { Text("Refresh all") }
        }
        Text(status.value, color = MaterialTheme.colorScheme.onSurfaceVariant)
        records.forEach { item ->
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = Color(0x553E5D80)
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(item.title, style = MaterialTheme.typography.titleMedium, color = Color(0xFFF5FAFF))
                    Text(item.content, color = Color(0xFFE2EAF5))
                    Text(item.kind + " · " + item.created_at, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    TextButton(
                        enabled = !busy.value,
                        onClick = {
                            busy.value = true
                            scope.launch {
                                try {
                                    val key = withContext(Dispatchers.IO) { keyStore.getOrCreateKey() }
                                    withContext(Dispatchers.IO) { api.deleteMemory(key, item.memory_id) }
                                    records.removeAll { it.memory_id == item.memory_id }
                                    status.value = "Memory deleted"
                                } catch (exception: Exception) {
                                    status.value = "Delete failed: " + (exception.message ?: "Unknown error")
                                } finally {
                                    busy.value = false
                                }
                            }
                        }
                    ) { Text("Delete") }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}
