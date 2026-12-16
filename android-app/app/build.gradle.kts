plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("com.google.devtools.ksp")
    id("com.google.gms.google-services")
}

android {
    namespace = "research.llmtiming.android"
    compileSdk = 34

    defaultConfig {
        applicationId = "research.llmtiming.android"
        minSdk = 26
        targetSdk = 34
        versionCode = providers.gradleProperty("androidVersionCode").orNull?.let {
            val code = it.toIntOrNull()
            require(code != null && code in 1..2_100_000_000) {
                "androidVersionCode must be an integer from 1 to 2100000000"
            }
            code
        } ?: 1
        versionName = providers.gradleProperty("androidVersionName").getOrElse("1.0.0")
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    val releaseSigning = providers.environmentVariable("ANDROID_KEYSTORE_PATH").orNull?.let { path ->
        val password = providers.environmentVariable("ANDROID_KEYSTORE_PASSWORD").get()
        signingConfigs.create("release") {
            storeFile = file(path)
            storePassword = password
            keyAlias = providers.environmentVariable("ANDROID_KEY_ALIAS").get()
            keyPassword = providers.environmentVariable("ANDROID_KEY_PASSWORD").orElse(password).get()
        }
    }

    buildTypes {
        release {
            signingConfig = releaseSigning
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        debug {
            isDebuggable = true
        }
    }

    buildFeatures {
        viewBinding = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("com.google.android.material:material:1.12.0")
    implementation("androidx.constraintlayout:constraintlayout:2.1.4")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.4")
    implementation("androidx.activity:activity-ktx:1.9.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    ksp("androidx.room:room-compiler:2.6.1")

    implementation("androidx.work:work-runtime-ktx:2.9.1")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
}

fun googleServicesFile(): File {
    val real = file("google-services.json")
    val example = file("google-services.json.example")
    if (!real.exists() && example.exists()) {
        example.copyTo(real, overwrite = false)
    }
    return real
}

googleServicesFile()
