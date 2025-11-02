plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.navigation.safeArgs)
    kotlin("plugin.serialization") version "1.9.10"
}

android {
    namespace = "com.stc.dabin.camera_ai"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.stc.dabin.camera_ai"
        minSdk = 29
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.toVersion(17)
        targetCompatibility = JavaVersion.toVersion(17)
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        viewBinding = true
    }
}

dependencies {

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.material)
    implementation(libs.androidx.activity)
    implementation(libs.androidx.constraintlayout)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.navigation.fragment.ktx)
    implementation(libs.androidx.camera.view)
    implementation(libs.androidx.camera.lifecycle)
    implementation(libs.androidx.camera.core)
    implementation(libs.androidx.camera.camera2)
    implementation(libs.jsch)
    implementation(libs.gson)
    implementation(libs.androidx.datastore.preferences)

    implementation(libs.androidx.media3.common.ktx)
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)

    //implementation (libs.tensorflow.lite.task.vision)
    implementation (libs.tasks.vision)

    implementation(libs.play.services.location)

// LiteRT GPU delegate (Google Play services TFLite GPU)
    implementation(libs.play.services.tflite.gpu)
    implementation("com.google.android.gms:play-services-tflite-gpu:16.4.0")

// LiteRT Java API
    implementation("com.google.android.gms:play-services-tflite-java:16.4.0")

// LiteRT Support library (Optional, for model & tensor utilities)
    implementation("com.google.android.gms:play-services-tflite-support:16.4.0")


    implementation("com.qualcomm.qti:qnn-runtime:2.34.0")
    implementation("com.qualcomm.qti:qnn-litert-delegate:2.34.0")

    implementation(project(":opencv"))

    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.6.0")


}