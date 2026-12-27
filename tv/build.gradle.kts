import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.osratube.tv"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.osratube.tv"
        minSdk = 26
        targetSdk = 37
        versionCode = providers.gradleProperty("OSRA_VERSION_CODE").orNull?.toIntOrNull() ?: 1
        versionName = providers.gradleProperty("OSRA_VERSION_NAME").orNull?.takeIf { it.isNotBlank() } ?: "0.1.0"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
        isCoreLibraryDesugaringEnabled = true
    }

    buildFeatures {
        compose = true
    }

    androidResources {
        generateLocaleConfig = true
    }
signingConfigs {
    create("release") {
        val storePath = providers.gradleProperty("OSRA_STORE_FILE").orNull
        if (!storePath.isNullOrBlank()) {
            storeFile = file(storePath)
            storePassword = providers.gradleProperty("OSRA_STORE_PASSWORD").get()
            keyAlias = providers.gradleProperty("OSRA_KEY_ALIAS").get()
            keyPassword = providers.gradleProperty("OSRA_KEY_PASSWORD").get()
        }
    }
}

buildTypes {
    debug {
        applicationIdSuffix = ".debug"
        versionNameSuffix = "-debug"
    }
    release {
        isMinifyEnabled = true
        isShrinkResources = true
        proguardFiles(
            getDefaultProguardFile("proguard-android-optimize.txt"),
            "proguard-rules.pro"
        )
        signingConfig = signingConfigs.getByName("release")
    }
}
}

kotlin {
    jvmToolchain(17)
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(project(":shared"))
    implementation(project(":extractor-newpipe"))
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.tv.material)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.kotlinx.coroutines.core)
    implementation("io.coil-kt:coil-compose:2.7.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation(libs.androidx.media3.exoplayer)
    implementation(libs.androidx.media3.exoplayer.hls)
    implementation(libs.androidx.media3.ui)
    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs_nio:2.0.4")
}
