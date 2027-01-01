plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kotlin.multiplatform.library)
    alias(libs.plugins.ksp)
}

val isAppleHost = System.getProperty("os.name").orEmpty().startsWith("Mac", ignoreCase = true)

kotlin {
    jvmToolchain(17)
    android {
        namespace = "com.osratube.shared"
        compileSdk = 37
        minSdk = 26
    }

    jvm("desktop")

    if (isAppleHost) {
        listOf(iosX64(), iosArm64(), iosSimulatorArm64()).forEach { target ->
            target.binaries.framework {
                baseName = "Shared"
                isStatic = true
            }
        }
    }

    applyDefaultHierarchyTemplate()

    sourceSets {
        commonMain.dependencies {
            api(libs.androidx.room.runtime)
            implementation(libs.kotlinx.coroutines.core)
        }

        val jvmSharedMain by creating {
            dependsOn(commonMain.get())
        }

        val androidMain by getting {
            dependsOn(jvmSharedMain)
        }

        val desktopMain by getting {
            dependsOn(jvmSharedMain)
            dependencies {
                implementation(libs.androidx.sqlite.bundled)
            }
        }

        commonTest.dependencies {
            implementation(kotlin("test"))
        }

        if (isAppleHost) {
            val iosMain by getting {
                dependencies {
                    implementation(libs.androidx.sqlite.bundled)
                }
            }
        }
    }
}

dependencies {
    add("kspAndroid", libs.androidx.room.compiler)
    add("kspDesktop", libs.androidx.room.compiler)
    if (isAppleHost) {
        add("kspIosX64", libs.androidx.room.compiler)
        add("kspIosArm64", libs.androidx.room.compiler)
        add("kspIosSimulatorArm64", libs.androidx.room.compiler)
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}
