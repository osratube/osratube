plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    id("com.google.devtools.ksp") // <-- أضف هذا السطر هنا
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
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            optimization {
                enable = true
                packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**")
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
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
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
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
    implementation("com.github.TeamNewPipe:NewPipeExtractor:v0.26.5")

    // مكتبة الاتصال بالإنترنت OkHttp
    implementation("com.squareup.okhttp3:okhttp:4.12.0")

    // مشغل الفيديو الحديث من جوجل (Media3 / ExoPlayer)
    implementation("androidx.media3:media3-exoplayer:1.4.1")
    implementation("androidx.media3:media3-ui:1.4.1")

    // مكتبة لعرض صور مصغرات الفيديوهات (Thumbnails)
    implementation("io.coil-kt:coil-compose:2.7.0")


    // مكتبات قاعدة بيانات Room
    implementation("androidx.room:room-runtime:2.7.0")
    implementation("androidx.room:room-ktx:2.7.0")
    ksp("androidx.room:room-compiler:2.7.0")
}