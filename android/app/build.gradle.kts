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
// HTTP is acceptable at build time only for loopback or literal private-LAN
// IPv4 hosts, e.g. a backend PC on the same Wi-Fi as the phone. Release
// builds still enforce HTTPS-only at runtime (network security config and
// endpoint validation), so this only enables personal debug sideloads. The
// check is pure string parsing (no DNS/InetAddress at configuration time)
// and mirrors isPrivateLanHost() in the app sources.
val jarvisApiHostOctets = jarvisApiUri.host?.split(".")?.mapNotNull { it.toIntOrNull() }
val jarvisApiHostAllowsHttp = jarvisApiUri.scheme == "http" && jarvisApiUri.host != null && (
    jarvisApiUri.host in setOf("localhost", "127.0.0.1") ||
        (
            jarvisApiHostOctets != null && jarvisApiHostOctets.size == 4 && (
                jarvisApiHostOctets[0] == 10 ||
                    (jarvisApiHostOctets[0] == 172 && jarvisApiHostOctets[1] in 16..31) ||
                    (jarvisApiHostOctets[0] == 192 && jarvisApiHostOctets[1] == 168)
                )
            )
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
        versionCode = providers.gradleProperty("JARVIS_VERSION_CODE").map { it.toInt() }.getOrElse(2)
        versionName = providers.gradleProperty("JARVIS_VERSION_NAME").orElse("0.2.0").get()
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
}
