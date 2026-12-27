import groovy.json.JsonSlurper

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.ksp)
}

android {
    namespace = "com.sekusarisu.nenami"
    compileSdk = 36

    sourceSets.getByName("main").setRoot("src")

    androidResources {
        localeFilters += "zh-rCN"
    }

    bundle {
        language {
            enableSplit = false
        }
    }

    defaultConfig {
        applicationId = "com.sekusarisu.nenami"
        minSdk = 28
        targetSdk = 36
        val apkVersionName = providers.gradleProperty("apkVersionName").orNull
        val apkVersionCode = providers.gradleProperty("apkVersionCode").orNull
        if (apkVersionName == null && apkVersionCode == null) {
            val updateFile = rootProject.layout.projectDirectory.file("update.json")
            val releaseInfo = JsonSlurper().parseText(providers.fileContents(updateFile).asText.get()) as Map<*, *>
            versionCode = releaseInfo["versionCode"] as Int
            versionName = releaseInfo["versionName"] as String
        } else {
            require(!apkVersionName.isNullOrBlank() && !apkVersionCode.isNullOrBlank()) {
                "请同时指定 apkVersionName 和 apkVersionCode"
            }
            versionName = apkVersionName
            versionCode = apkVersionCode.toInt()
        }

        ndk {
            abiFilters += "arm64-v8a"
        }
    }

    signingConfigs {
        create("release") {
            val ks = System.getenv("KEYSTORE_FILE")
            if (ks != null && file(ks).exists()) {
                storeFile = file(ks)
                storePassword = System.getenv("KEYSTORE_PASSWORD")
                keyAlias = System.getenv("KEY_ALIAS")
                keyPassword = System.getenv("KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.getByName("release")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures { compose = true; buildConfig = true }
}

dependencies {
    // Core Android
    implementation(libs.androidx.core.ktx)
    implementation(libs.appcompat)
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.activity.compose)

    // Compose BOM
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.graphics)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons.extended)
    implementation(libs.reorderable)

    // Voyager Navigation
    implementation(libs.voyager.navigator)
    implementation(libs.voyager.screenmodel)
    implementation(libs.voyager.transitions)
    implementation(libs.voyager.koin)

    // Koin DI
    implementation(platform(libs.koin.bom))
    implementation(libs.koin.core)
    implementation(libs.koin.android)
    implementation(libs.koin.compose)

    // Ktor Client
    implementation(libs.ktor.client.core)
    implementation(libs.ktor.client.okhttp)
    implementation(libs.ktor.client.content.negotiation)
    implementation(libs.ktor.client.websockets)
    implementation(libs.ktor.serialization.kotlinx.json)

    // Serialization
    implementation(libs.kotlinx.serialization.json)

    // Room Database
    implementation(libs.room.runtime)
    ksp(libs.room.compiler)

    // Vico Charts
    implementation(libs.vico.compose.m3)

    // SSH Terminal (termux terminal-view via JitPack)
    implementation(libs.termux.terminal.view)

    // Security
    implementation(libs.biometric)

    // DataStore Preferences
    implementation(libs.datastore.preferences)
}
