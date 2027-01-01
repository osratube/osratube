plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.osratube"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.osratube"
        minSdk = 26
        targetSdk = 37
        versionCode = providers.gradleProperty("OSRA_VERSION_CODE").orNull?.toIntOrNull() ?: 1
        versionName = providers.gradleProperty("OSRA_VERSION_NAME").orNull?.takeIf { it.isNotBlank() } ?: "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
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
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
        isCoreLibraryDesugaringEnabled = true // <-- أضف هذا السطر
    }
    buildFeatures {
        compose = true
    }
    androidResources {
        generateLocaleConfig = true
    }
}

dependencies {
    implementation(project(":shared"))
    implementation(project(":extractor-newpipe"))
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.work.runtime.ktx)
    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)

    // المكتبة الضرورية لدعم ميزات جافا الحديثة على كل الأجهزة
    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs_nio:2.0.4")

    // محرك استخراج بيانات يوتيوب (NewPipeExtractor)
    //implementation("com.github.teamnewpipe:NewPipeExtractor:v0.26.0")
    implementation(libs.newpipe.extractor)

    // مكتبة الاتصال بالإنترنت OkHttp
    implementation("com.squareup.okhttp3:okhttp:4.12.0")

    // مشغل الفيديو الحديث من جوجل (Media3 / ExoPlayer)
    implementation(libs.androidx.media3.exoplayer)
    implementation(libs.androidx.media3.exoplayer.hls)
    implementation(libs.androidx.media3.ui)
    implementation(libs.androidx.media3.cast)

    // مكتبة لعرض صور مصغرات الفيديوهات (Thumbnails)
    implementation("io.coil-kt:coil-compose:2.7.0")

}