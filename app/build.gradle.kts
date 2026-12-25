import java.util.Base64

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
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
    namespace = "com.carlauncher"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.carlauncher"
        minSdk = 21
        targetSdk = 28
        versionCode = 2
        versionName = "0.2"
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

    buildFeatures {
        compose = true
    }

    composeOptions {
        kotlinCompilerExtensionVersion = "1.5.15"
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
    val composeBom = platform("androidx.compose:compose-bom:2024.09.00")
    implementation(composeBom)
    implementation("androidx.activity:activity-compose:1.9.2")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.material3:material3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
}
