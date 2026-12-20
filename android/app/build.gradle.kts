import java.net.URI

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
}

val jarvisApiBaseUrl = providers.gradleProperty("JARVIS_API_BASE_URL")
    .orElse("https://localhost.invalid/api/v1/")
    .get()
val jarvisApiUri = URI(jarvisApiBaseUrl)
// HTTP is acceptable at build time only for loopback or site-local (private
// LAN) hosts, e.g. a backend PC on the same Wi-Fi as the phone. Release
// builds still enforce HTTPS-only at runtime (network security config and
// endpoint validation), so this only enables personal debug sideloads.
// (Kept as a plain value: top-level functions are not reliable in Gradle
// Kotlin DSL build scripts.)
val jarvisHostOctets = jarvisApiUri.host
    ?.split(".")
    ?.map { it.toIntOrNull() }
val jarvisIsPrivateLanIpv4 = jarvisHostOctets?.let { octets ->
    octets.size == 4 &&
        octets.all { it != null && it in 0..255 } &&
        (
            octets[0] == 10 ||
                (octets[0] == 172 && (octets[1] ?: -1) in 16..31) ||
                (octets[0] == 192 && octets[1] == 168)
        )
} == true
val jarvisApiHostAllowsHttp = jarvisApiUri.scheme == "http" &&
    jarvisApiUri.host != null &&
    (
        jarvisApiUri.host in setOf("localhost", "127.0.0.1") ||
            jarvisIsPrivateLanIpv4
    )
require(
    jarvisApiUri.isAbsolute &&
        jarvisApiUri.host != null &&
        jarvisApiUri.userInfo == null &&
        jarvisApiUri.query == null &&
        jarvisApiUri.fragment == null &&
        jarvisApiUri.path.orEmpty().endsWith("/") &&
        (
            jarvisApiUri.scheme == "https" || jarvisApiHostAllowsHttp
        )
) {
    "JARVIS_API_BASE_URL must be an HTTPS URL, or HTTP only for localhost/127.0.0.1/a private LAN IP, with a trailing slash and no credentials, query, or fragment."
}
val escapedJarvisApiBaseUrl = jarvisApiBaseUrl
    .replace("\\", "\\\\")
    .replace("\"", "\\\"")

val releaseStoreFile = providers.environmentVariable("JARVIS_RELEASE_STORE_FILE").orNull
val releaseStorePassword = providers.environmentVariable("JARVIS_RELEASE_STORE_PASSWORD").orNull
val releaseKeyAlias = providers.environmentVariable("JARVIS_RELEASE_KEY_ALIAS").orNull
val releaseKeyPassword = providers.environmentVariable("JARVIS_RELEASE_KEY_PASSWORD").orNull
val releaseSigningConfigured = listOf(
    releaseStoreFile,
    releaseStorePassword,
    releaseKeyAlias,
    releaseKeyPassword
).all { !it.isNullOrBlank() }

android {
    namespace = "ai.jarvis"
    compileSdk = 35

    defaultConfig {
        applicationId = "ai.jarvis"
        minSdk = 26
        targetSdk = 35
        versionCode = providers.gradleProperty("JARVIS_VERSION_CODE").map { it.toInt() }.getOrElse(9)
        versionName = providers.gradleProperty("JARVIS_VERSION_NAME").orElse("0.4.5").get()
        buildConfigField("String", "JARVIS_API_BASE_URL", "\"$escapedJarvisApiBaseUrl\"")
    }

    signingConfigs {
        if (releaseSigningConfigured) {
            create("release") {
                storeFile = file(releaseStoreFile!!)
                storePassword = releaseStorePassword!!
                keyAlias = releaseKeyAlias!!
                keyPassword = releaseKeyPassword!!
            }
        }
    }

    buildTypes {
        getByName("release") {
            isMinifyEnabled = false
            if (releaseSigningConfigured) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.activity:activity-compose:1.10.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui-tooling-preview")
    debugImplementation("androidx.compose.ui:ui-tooling")

    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    ksp("androidx.room:room-compiler:2.6.1")

    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("com.squareup.retrofit2:retrofit:2.11.0")
    implementation("com.squareup.retrofit2:converter-gson:2.11.0")
    implementation("com.google.mlkit:text-recognition:16.0.1")

    testImplementation("junit:junit:4.13.2")
}
