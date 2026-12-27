plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.ling.notes_android"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.ling.notes_android"
        minSdk = 24
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // Reserved backend endpoint for the future sync service. The app runs fully offline
        // while this points at the documented placeholder host.
        buildConfigField("String", "SYNC_BASE_URL", "\"https://api.moji-notes.example/\"")
    }

    buildTypes {
        release {
            optimization {
                enable = false
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.ktx)
    implementation(libs.androidx.activity.ktx)
    // Vendored AAR: the offline cache only holds material-icons-core 1.4.0, which the
    // Compose BOM would otherwise try to upgrade to an unavailable version.
    implementation(files("libs/material-icons-core-1.4.0.aar"))
    implementation(libs.kotlinx.coroutines.android)
    // MMKV 1.3.4 is vendored as a local AAR so the project builds without network access.
    implementation(files("libs/mmkv-1.3.4.aar"))
    implementation(libs.retrofit)
    implementation(libs.retrofit.converter.gson)
    implementation(libs.okhttp)
    implementation(libs.okhttp.logging)
    implementation(libs.gson)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}

configurations.configureEach {
    resolutionStrategy {
        // Keep the Kotlin common stdlib aligned with the Kotlin 2.2.10 toolchain cached offline.
        force("org.jetbrains.kotlin:kotlin-stdlib-common:2.2.10")
        // Gson 2.11.0 asks for 2.27.0, which is absent from the offline artifact store.
        force("com.google.errorprone:error_prone_annotations:2.30.0")
    }
}
