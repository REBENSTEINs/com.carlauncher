import java.util.Base64

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

val ciKeystore = layout.buildDirectory.file("ci-debug.keystore")

val prepareCiKeystore = tasks.register("prepareCiKeystore") {
    val source = file("debug.keystore.b64")
    val output = ciKeystore
    inputs.file(source)
    outputs.file(output)
    doLast {
        val out = output.get().asFile
        out.parentFile.mkdirs()
        out.writeBytes(Base64.getDecoder().decode(source.readText().trim()))
    }
}

tasks.named("preBuild").configure {
    dependsOn(prepareCiKeystore)
}

android {
    namespace = "com.carlauncher.app"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.carlauncher.app"
        minSdk = 31
        targetSdk = 32
        versionCode = 3
        versionName = "1.0"
    }

    signingConfigs {
        getByName("debug") {
            storeFile = file(ciKeystore)
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
            enableV1Signing = true
            enableV2Signing = true
        }
    }

    buildTypes {
        debug {
            signingConfig = signingConfigs.getByName("debug")
        }
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("debug")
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
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.09.03"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.9.2")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.6")
    implementation("androidx.core:core-ktx:1.13.1")
}
