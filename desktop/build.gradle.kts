import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.compose.multiplatform)
    application
}

application {
    mainClass.set("com.osratube.desktop.DesktopAppKt")
}

kotlin {
    jvmToolchain(17)
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(project(":shared"))
    implementation(project(":shared-ui"))
    implementation(project(":extractor-newpipe"))
    implementation(libs.kotlinx.coroutines.core)
    implementation(compose.desktop.currentOs)
    implementation(compose.material3)
}

tasks.register<JavaExec>("runCli") {
    group = "application"
    description = "Runs the OsraTube desktop CLI harness"
    mainClass.set("com.osratube.desktop.MainKt")
    classpath = sourceSets["main"].runtimeClasspath
}
