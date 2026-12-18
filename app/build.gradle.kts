plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.vynza.music"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.vynza.music"
        minSdk = 24
        targetSdk = 34
        versionCode = 1
        versionName = "1.0.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    val debugApi = providers.gradleProperty("vynzaApiUrl").orElse("http://10.0.2.2:8085/api/v1/").get()
    val releaseApi = providers.gradleProperty("vynzaReleaseApiUrl").orElse("").get()
    fun apiConstant(raw: String): String {
        val value = raw.trim().let { if (it.isEmpty()) "" else it.trimEnd('/') + "/" }
        require(value.isEmpty() || Regex("""https?://[A-Za-z0-9.\-:\[\]/_]+""").matches(value)) {
            "Use an HTTP(S) API URL without credentials, query parameters or fragments."
        }
        return "\"$value\""
    }
    require(releaseApi.isBlank() || releaseApi.startsWith("https://")) { "Release API requires HTTPS." }
    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            buildConfigField("String", "API_URL", apiConstant(debugApi))
        }
        release {
            buildConfigField("String", "API_URL", apiConstant(releaseApi))
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt")
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    composeOptions { kotlinCompilerExtensionVersion = "1.5.10" }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.02.02"))
    implementation("androidx.activity:activity-compose:1.8.2")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.7.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.7.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.7.0")
    implementation("io.coil-kt:coil-compose:2.6.0")
    implementation("com.squareup.retrofit2:retrofit:2.9.0")
    implementation("com.squareup.retrofit2:converter-gson:2.9.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("androidx.media3:media3-exoplayer:1.2.1")
    implementation("androidx.media3:media3-session:1.2.1")
    implementation("androidx.media3:media3-datasource-okhttp:1.2.1")
    testImplementation("junit:junit:4.13.2")
}
