package ai.jarvis.data.remote

import ai.jarvis.BuildConfig
import ai.jarvis.data.local.ApiTokenStore
import ai.jarvis.data.local.isPrivateLanHost
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.Header
import retrofit2.http.Path
import retrofit2.http.Query
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT

data class HealthResponse(val status: String)
data class MemoryCreateRequest(
    val title: String,
    val content: String,
    val kind: String = "note"
)
data class MemoryRecordResponse(
    val memory_id: String,
    val title: String,
    val content: String,
    val kind: String,
    val created_at: String,
    val updated_at: String
)
data class MemorySearchResponse(
    val items: List<MemoryRecordResponse>,
    val count: Int
)
data class LearningCourseResponse(
    val id: String,
    val title: String,
    val provider: String,
    val category: String,
    val url: String,
    val description: String,
    val level: String = "all",
    val pricing: String = "unknown",
    val language: String = "English",
    val region_note: String = "",
    val official: Boolean = false
)
data class LearningProgressRequest(
    val status: String,
    val progress_percent: Int,
    val notes: String = ""
)
data class LearningProgressResponse(
    val course_id: String,
    val status: String,
    val progress_percent: Int,
    val notes: String,
    val updated_at: String
)
data class VersionResponse(val name: String, val version: String, val environment: String)
data class DeviceRegistrationRequest(
    val device_id: String,
    val device_label: String,
    val android_api_level: Int,
    val app_version: String
)
data class DeviceRegistrationResponse(
    val device_id: String,
    val device_label: String,
    val android_api_level: Int?,
    val app_version: String,
    val created_at: String,
    val last_seen_at: String
)
data class DeviceCapabilitiesResponse(
    val supported_modes: List<String>,
    val cloud_models_enabled: Boolean,
    val local_inference_supported: Boolean
)
data class DiagnosticsRequest(
    val report_type: String,
    val app_version: String,
    val summary: String = ""
)
data class DiagnosticsResponse(val status: String, val report_type: String)

data class AiModelResponse(
    val provider: String,
    val model_id: String,
    val display_name: String,
    val kind: String,
    val configured: Boolean,
    val available: Boolean?,
    val capabilities: List<String>
)
data class AiRouteRequest(
    val task_type: String = "chat",
    val privacy_mode: String = "local_only",
    val device_tier: String = "standard"
)
data class AiRouteResponse(
    val status: String,
    val provider: String?,
    val model_id: String?,
    val kind: String?,
    val reason: String
)
data class AiChatMessage(val role: String, val content: String)
data class AiChatRequest(
    val task_type: String = "chat",
    val privacy_mode: String = "local_only",
    val device_tier: String = "standard",
    val messages: List<AiChatMessage>,
    val max_tokens: Int = 512,
    val temperature: Double = 0.4
)
data class AiChatResponse(
    val provider: String,
    val model_id: String,
    val content: String
)

data class AgentTemplateResponse(
    val id: String,
    val name: String,
    val description: String,
    val task_type: String,
    val system_prompt: String = ""
)
data class AgentRecordResponse(
    val id: String,
    val name: String,
    val description: String = "",
    val task_type: String = "chat",
    val system_prompt: String = "",
    val model_preference: String? = null,
    val status: String,
    val created_at: String
)
data class AgentInferenceRequest(
    val input_text: String,
    val privacy_mode: String = "local_only",
    val device_tier: String = "standard",
    val max_tokens: Int = 512,
    val temperature: Double = 0.4
)
data class AgentInferenceResponse(
    val agent_id: String,
    val provider: String,
    val model_id: String,
    val content: String
)

data class AgentRunStepRequest(
    val agent_id: String,
    val tool_id: String,
    val input_text: String? = null
)
data class AgentRunCreateRequest(val steps: List<AgentRunStepRequest>)
data class AgentRunTaskResponse(
    val task_id: String,
    val agent_id: String,
    val tool_id: String,
    val status: String,
    val created_at: String = "",
    val updated_at: String = "",
    val result: Map<String, Any>? = null,
    val error: String? = null,
    val verified: Boolean = false
)
data class AgentRunStepResponse(
    val position: Int,
    val agent_id: String,
    val task: AgentRunTaskResponse
)
data class AgentRunResponse(
    val run_id: String,
    val status: String,
    val steps: List<AgentRunStepResponse>,
    val error: String? = null
)

interface JarvisApi {
    @POST("agent-runs")
    suspend fun runAgentPipeline(
        @Body request: AgentRunCreateRequest
    ): AgentRunResponse

    @GET("agents/templates")
    suspend fun agentTemplates(): List<AgentTemplateResponse>

    @GET("agents")
    suspend fun listAgents(): List<AgentRecordResponse>

    @POST("agents/from-template/{template_id}")
    suspend fun createAgentFromTemplate(
        @Path("template_id") templateId: String
    ): AgentRecordResponse

    @POST("agents/{agent_id}/start")
    suspend fun startAgent(
        @Path("agent_id") agentId: String
    ): AgentRecordResponse

    @POST("agents/{agent_id}/stop")
    suspend fun stopAgent(
        @Path("agent_id") agentId: String
    ): AgentRecordResponse

    @POST("agents/{agent_id}/invoke")
    suspend fun invokeAgent(
        @Path("agent_id") agentId: String,
        @Body request: AgentInferenceRequest
    ): AgentInferenceResponse

    @POST("memory")
    suspend fun createMemory(
        @Header("X-JARVIS-Memory-Key") memoryKey: String,
        @Body request: MemoryCreateRequest
    ): MemoryRecordResponse

    @GET("memory")
    suspend fun searchMemory(
        @Header("X-JARVIS-Memory-Key") memoryKey: String,
        @Query("query") query: String? = null,
        @Query("limit") limit: Int = 50
    ): MemorySearchResponse

    @DELETE("memory/{memory_id}")
    suspend fun deleteMemory(
        @Header("X-JARVIS-Memory-Key") memoryKey: String,
        @Path("memory_id") memoryId: String
    )
    
    @GET("learning/courses")
    suspend fun learningCourses(): List<LearningCourseResponse>

    @PUT("learning/courses/{course_id}/progress")
    suspend fun updateLearningProgress(
        @retrofit2.http.Path("course_id") courseId: String,
        @Body request: LearningProgressRequest
    ): LearningProgressResponse


    @GET("health")
    suspend fun health(): HealthResponse

    @GET("version")
    suspend fun version(): VersionResponse

    @POST("device/register")
    suspend fun registerDevice(
        @Body request: DeviceRegistrationRequest
    ): DeviceRegistrationResponse

    @GET("device/capabilities")
    suspend fun deviceCapabilities(): DeviceCapabilitiesResponse

    @POST("diagnostics")
    suspend fun submitDiagnostics(
        @Body request: DiagnosticsRequest
    ): DiagnosticsResponse

    @GET("ai/models")
    suspend fun aiModels(): List<AiModelResponse>

    @POST("ai/route")
    suspend fun routeAiRequest(
        @Body request: AiRouteRequest
    ): AiRouteResponse

    @POST("ai/chat")
    suspend fun aiChat(
        @Body request: AiChatRequest
    ): AiChatResponse

    companion object {
        /**
         * Creates an API client that reads the optional owner token at request time.
         * The token is attached only to HTTPS endpoints or exact app-local loopback
         * hosts. In debug builds it may also be attached to a literal
         * private-LAN HTTP endpoint (backend on the same trusted Wi-Fi).
         */
        fun create(
            baseUrl: String,
            tokenStore: ApiTokenStore? = null
        ): JarvisApi {
            val client = OkHttpClient.Builder()
                .addInterceptor { chain ->
                    val request = chain.request()
                    val token = tokenStore?.readToken()
                    val secureTransport = request.url.isHttps ||
                        request.url.host in setOf("localhost", "127.0.0.1") ||
                        (BuildConfig.DEBUG && isPrivateLanHost(request.url.host))
                    val authenticatedRequest = if (!token.isNullOrBlank() && secureTransport) {
                        request.newBuilder()
                            .header("Authorization", "Bearer $token")
                            .build()
                    } else {
                        request
                    }
                    chain.proceed(authenticatedRequest)
                }
                .build()

            return Retrofit.Builder()
                .baseUrl(baseUrl)
                .client(client)
                .addConverterFactory(GsonConverterFactory.create())
                .build()
                .create(JarvisApi::class.java)
        }
    }
}
