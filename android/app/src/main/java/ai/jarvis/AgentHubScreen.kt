package ai.jarvis

import ai.jarvis.data.remote.AgentInferenceRequest
import ai.jarvis.data.remote.AgentRunCreateRequest
import ai.jarvis.data.remote.AgentRunStepRequest
import ai.jarvis.data.remote.AgentRecordResponse
import ai.jarvis.data.remote.AgentTemplateResponse
import ai.jarvis.data.remote.JarvisApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

/**
 * Android client for the real backend agent APIs.
 * Agents are bounded text specialists; this screen does not grant device,
 * shell, browser, filesystem, account, or background execution privileges.
 */
@Composable
fun AgentHubScreen(api: JarvisApi, onBack: () -> Unit) {
    val templates = remember { mutableStateListOf<AgentTemplateResponse>() }
    val agents = remember { mutableStateListOf<AgentRecordResponse>() }
    val selectedAgentId = remember { mutableStateOf("") }
    val taskInput = remember { mutableStateOf("") }
    val taskOutput = remember { mutableStateOf("") }
    val status = remember { mutableStateOf("Connecting to ORION agent services…") }
    val busy = remember { mutableStateOf(false) }
    val allowCloud = remember { mutableStateOf(false) }
    val pipelineAgentOneId = remember { mutableStateOf("") }
    val pipelineAgentTwoId = remember { mutableStateOf("") }
    val pipelineToolOne = remember { mutableStateOf("text.trim") }
    val pipelineToolTwo = remember { mutableStateOf("text.uppercase") }
    val pipelineOutput = remember { mutableStateOf("") }
    val pipelineTools = listOf("text.trim", "text.uppercase", "text.lowercase", "text.slugify")
    val scope = rememberCoroutineScope()

    suspend fun reload() {
        val loadedTemplates = api.agentTemplates()
        val loadedAgents = api.listAgents()
        templates.clear()
        templates.addAll(loadedTemplates)
        agents.clear()
        agents.addAll(loadedAgents)
        val activeIds = loadedAgents.filter { it.status == "active" }.map { it.id }
        if (selectedAgentId.value !in activeIds) {
            selectedAgentId.value = activeIds.firstOrNull().orEmpty()
        }
        if (pipelineAgentOneId.value !in activeIds) {
            pipelineAgentOneId.value = activeIds.firstOrNull().orEmpty()
        }
        if (pipelineAgentTwoId.value !in activeIds) {
            pipelineAgentTwoId.value = activeIds.getOrNull(1)?.takeIf { it != pipelineAgentOneId.value }
                ?: activeIds.firstOrNull().orEmpty()
        }
        status.value = "Backend connected · ${loadedTemplates.size} specialist templates · ${loadedAgents.size} saved agents"
    }

    LaunchedEffect(api) {
        try {
            reload()
        } catch (exception: Exception) {
            status.value = "Agent Hub could not connect: ${exception.message?.take(150) ?: "check backend URL and token in Settings"}"
        }
    }

    val activeAgents = agents.filter { it.status == "active" }
    fun nextPipelineAgent(currentId: String): String {
        if (activeAgents.isEmpty()) return currentId
        val currentIndex = activeAgents.indexOfFirst { it.id == currentId }
        return activeAgents[(currentIndex + 1).mod(activeAgents.size)].id
    }
    fun nextPipelineTool(current: String): String {
        val index = pipelineTools.indexOf(current).coerceAtLeast(-1)
        return pipelineTools[(index + 1).mod(pipelineTools.size)]
    }

    Column(
        modifier = Modifier.fillMaxSize()
            .background(Color(0xFF090711))
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("‹ Home", color = Color(0xFFFF8A9B)) }
            Text(
                "AGENT COMMAND HUB",
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 19.sp
            )
        }
        Surface(
            color = Color(0xFF24101B),
            shape = RoundedCornerShape(16.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0x66FF486B))
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("ORION SPECIALIST NETWORK", color = Color(0xFFFF8297), fontWeight = FontWeight.Bold)
                Text(status.value, color = Color(0xFFE8EAF2), fontSize = 12.sp)
                Text(
                    "Add a specialist, activate it, then send it a text task. Model access follows the privacy switch below.",
                    color = Color(0xFFB8BDCC),
                    fontSize = 12.sp
                )
                Button(
                    enabled = !busy.value,
                    onClick = {
                        scope.launch {
                            busy.value = true
                            try {
                                reload()
                            } catch (exception: Exception) {
                                status.value = "Refresh failed: ${exception.message?.take(120) ?: "backend unavailable"}"
                            } finally {
                                busy.value = false
                            }
                        }
                    }
                ) { Text("Refresh agents") }
            }
        }

        Text("SPECIALIST TEMPLATES", color = Color(0xFFFF8297), fontWeight = FontWeight.Bold)
        if (templates.isEmpty()) {
            Text(
                "No templates loaded yet. Connect the backend and tap Refresh agents.",
                color = Color(0xFFBAC3D4),
                fontSize = 13.sp
            )
        }
        templates.forEach { template ->
            Surface(
                color = Color(0xFF151727),
                shape = RoundedCornerShape(14.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0x333E526E))
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(template.name, color = Color.White, fontWeight = FontWeight.SemiBold)
                        Text(template.description, color = Color(0xFFB7C0D0), fontSize = 11.sp)
                        Text(template.task_type.uppercase(), color = Color(0xFFFF9DAE), fontSize = 10.sp)
                    }
                    Button(
                        enabled = !busy.value,
                        onClick = {
                            scope.launch {
                                busy.value = true
                                try {
                                    val created = api.createAgentFromTemplate(template.id)
                                    status.value = "Added ${created.name} · activate it below to use it"
                                    reload()
                                } catch (exception: Exception) {
                                    status.value = "Could not add ${template.name}: ${exception.message?.take(120) ?: "request failed"}"
                                } finally {
                                    busy.value = false
                                }
                            }
                        }
                    ) { Text("ADD") }
                }
            }
        }

        Text("YOUR AGENTS", color = Color(0xFFFF8297), fontWeight = FontWeight.Bold)
        if (agents.isEmpty()) {
            Text("Add a specialist template above to create your first agent.", color = Color(0xFFBAC3D4), fontSize = 13.sp)
        }
        agents.forEach { agent ->
            val isActive = agent.status == "active"
            Surface(
                modifier = Modifier.fillMaxWidth().clickable {
                    if (isActive) selectedAgentId.value = agent.id
                },
                color = if (selectedAgentId.value == agent.id) Color(0xFF321624) else Color(0xFF151727),
                shape = RoundedCornerShape(14.dp),
                border = androidx.compose.foundation.BorderStroke(
                    1.dp,
                    if (selectedAgentId.value == agent.id) Color(0xFFFF7186) else Color(0x333E526E)
                )
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(agent.name, color = Color.White, fontWeight = FontWeight.SemiBold)
                        Text("${agent.task_type} · ${agent.status}", color = Color(0xFFBAC3D4), fontSize = 11.sp)
                        if (isActive) Text("Tap card to select", color = Color(0xFFFFA5B4), fontSize = 10.sp)
                    }
                    Button(
                        enabled = !busy.value,
                        onClick = {
                            scope.launch {
                                busy.value = true
                                try {
                                    if (isActive) api.stopAgent(agent.id) else api.startAgent(agent.id)
                                    reload()
                                } catch (exception: Exception) {
                                    status.value = "Agent update failed: ${exception.message?.take(120) ?: "request failed"}"
                                } finally {
                                    busy.value = false
                                }
                            }
                        }
                    ) { Text(if (isActive) "PAUSE" else "START") }
                }
            }
        }

        Text("RUN A TASK", color = Color(0xFFFF8297), fontWeight = FontWeight.Bold)
        val selectedAgent = agents.firstOrNull { it.id == selectedAgentId.value && it.status == "active" }
        Text(
            selectedAgent?.let { "Selected: ${it.name}" } ?: "Select an active agent above before running a task.",
            color = Color(0xFFBAC3D4),
            fontSize = 12.sp
        )
        OutlinedTextField(
            value = taskInput.value,
            onValueChange = { taskInput.value = it.take(12000) },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Describe the task for your agent") },
            minLines = 3,
            maxLines = 6
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(Modifier.weight(1f)) {
                Text("Allow cloud for this task", color = Color.White)
                Text("OFF = local-only model routing", color = Color(0xFFB7C0D0), fontSize = 10.sp)
            }
            Switch(checked = allowCloud.value, onCheckedChange = { allowCloud.value = it })
        }
        Button(
            modifier = Modifier.fillMaxWidth(),
            enabled = !busy.value && selectedAgent != null && taskInput.value.isNotBlank(),
            onClick = {
                val agent = selectedAgent ?: return@Button
                scope.launch {
                    busy.value = true
                    taskOutput.value = ""
                    try {
                        val result = api.invokeAgent(
                            agent.id,
                            AgentInferenceRequest(
                                input_text = taskInput.value.trim(),
                                privacy_mode = if (allowCloud.value) "allow_cloud" else "local_only"
                            )
                        )
                        taskOutput.value = result.content
                        status.value = "Task completed · ${result.provider} / ${result.model_id}"
                    } catch (exception: Exception) {
                        taskOutput.value = "Task failed: ${exception.message?.take(220) ?: "check model and backend configuration"}"
                    } finally {
                        busy.value = false
                    }
                }
            }
        ) {
            Text(if (busy.value) "WORKING…" else "RUN SELECTED AGENT")
        }
        if (taskOutput.value.isNotBlank()) {
            Surface(
                color = Color(0xFF171B2C),
                shape = RoundedCornerShape(16.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0x556D91B8))
            ) {
                Text(
                    taskOutput.value,
                    modifier = Modifier.padding(14.dp),
                    color = Color(0xFFF0F3FA),
                    fontSize = 13.sp
                )
            }
        }

        Text("VERIFIED MULTI-AGENT PIPELINE", color = Color(0xFFFF8297), fontWeight = FontWeight.Bold)
        Text(
            "Pass verified text from one specialist to another. Both steps are checked by the backend before the next step can continue.",
            color = Color(0xFFBAC3D4),
            fontSize = 11.sp
        )
        val firstPipelineAgent = activeAgents.firstOrNull { it.id == pipelineAgentOneId.value }
        val secondPipelineAgent = activeAgents.firstOrNull { it.id == pipelineAgentTwoId.value }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(
                enabled = activeAgents.size >= 2 && !busy.value,
                onClick = {
                    val previous = pipelineAgentOneId.value
                    val next = nextPipelineAgent(previous)
                    pipelineAgentOneId.value = next
                    if (next == pipelineAgentTwoId.value) pipelineAgentTwoId.value = previous
                },
                modifier = Modifier.weight(1f)
            ) {
                Text("STEP 1 · ${firstPipelineAgent?.name ?: "Select agent"}", color = Color(0xFFFFA4B4))
            }
            TextButton(
                enabled = activeAgents.size >= 2 && !busy.value,
                onClick = {
                    val previous = pipelineAgentTwoId.value
                    val next = nextPipelineAgent(previous)
                    pipelineAgentTwoId.value = next
                    if (next == pipelineAgentOneId.value) pipelineAgentOneId.value = previous
                },
                modifier = Modifier.weight(1f)
            ) {
                Text("STEP 2 · ${secondPipelineAgent?.name ?: "Select agent"}", color = Color(0xFFFFA4B4))
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(
                enabled = !busy.value,
                onClick = { pipelineToolOne.value = nextPipelineTool(pipelineToolOne.value) },
                modifier = Modifier.weight(1f)
            ) { Text("Tool 1: ${pipelineToolOne.value.removePrefix("text.")}", color = Color.White) }
            TextButton(
                enabled = !busy.value,
                onClick = { pipelineToolTwo.value = nextPipelineTool(pipelineToolTwo.value) },
                modifier = Modifier.weight(1f)
            ) { Text("Tool 2: ${pipelineToolTwo.value.removePrefix("text.")}", color = Color.White) }
        }
        Button(
            modifier = Modifier.fillMaxWidth(),
            enabled = !busy.value && activeAgents.size >= 2 &&
                firstPipelineAgent != null && secondPipelineAgent != null &&
                firstPipelineAgent.id != secondPipelineAgent.id && taskInput.value.isNotBlank(),
            onClick = {
                val first = firstPipelineAgent ?: return@Button
                val second = secondPipelineAgent ?: return@Button
                scope.launch {
                    busy.value = true
                    pipelineOutput.value = ""
                    try {
                        val result = api.runAgentPipeline(
                            AgentRunCreateRequest(
                                steps = listOf(
                                    AgentRunStepRequest(
                                        agent_id = first.id,
                                        tool_id = pipelineToolOne.value,
                                        input_text = taskInput.value.trim()
                                    ),
                                    AgentRunStepRequest(
                                        agent_id = second.id,
                                        tool_id = pipelineToolTwo.value
                                    )
                                )
                            )
                        )
                        val finalResult = result.steps.lastOrNull()?.task?.result?.get("text")?.toString()
                        val verification = result.steps.joinToString("\n") { step ->
                            "Step ${step.position}: ${step.task.status} · verified=${step.task.verified}"
                        }
                        pipelineOutput.value = buildString {
                            append("Run status: ${result.status}\n")
                            append(verification)
                            if (!result.error.isNullOrBlank()) append("\nStopped: ${result.error}")
                            if (!finalResult.isNullOrBlank()) append("\n\nFinal output:\n${finalResult}")
                        }
                        status.value = "Multi-agent run ${result.status} · ${result.steps.size} verified steps"
                    } catch (exception: Exception) {
                        pipelineOutput.value = "Pipeline failed: ${exception.message?.take(220) ?: "check backend connection"}"
                    } finally {
                        busy.value = false
                    }
                }
            }
        ) { Text("RUN 2-AGENT PIPELINE") }
        if (pipelineOutput.value.isNotBlank()) {
            Surface(
                color = Color(0xFF171B2C),
                shape = RoundedCornerShape(16.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0x66FF7186))
            ) {
                Text(
                    pipelineOutput.value,
                    modifier = Modifier.padding(14.dp),
                    color = Color(0xFFF0F3FA),
                    fontSize = 12.sp
                )
            }
        }
        Text(
            "Pipeline uses only text.trim, uppercase, lowercase, and slugify. These operations return text so each verified result can safely feed the next step.",
            color = Color(0xFF8794AA),
            fontSize = 10.sp
        )
        Spacer(Modifier.height(12.dp))
        Text(
            "Safety boundary: specialists perform text inference only. The current gateway does not give them unrestricted device, shell, filesystem, browser, account, or background-control access.",
            color = Color(0xFF8794AA),
            fontSize = 10.sp
        )
    }
}
