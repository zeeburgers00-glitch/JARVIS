package ai.jarvis.data.remote

import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST

data class HealthResponse(val status: String)
data class VersionResponse(val name: String, val version: String, val environment: String)
data class DeviceRegistrationRequest(
    val device_label: String,
    val android_api_level: Int,
    val app_version: String
)
data class DeviceRegistrationResponse(val status: String, val device_label: String)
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

interface JarvisApi {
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

    companion object {
        fun create(baseUrl: String): JarvisApi =
            Retrofit.Builder()
                .baseUrl(baseUrl)
                .addConverterFactory(GsonConverterFactory.create())
                .build()
                .create(JarvisApi::class.java)
    }
}
