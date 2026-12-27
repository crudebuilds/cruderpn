import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
    kotlin("android")
}

android {
    namespace = "org.stylorpn"
    compileSdk = 36
    defaultConfig {
        applicationId = "org.stylorpn"
        minSdk = 26
        targetSdk = 36
        versionCode = 2
        versionName = "0.2"
    }
    buildTypes {
        // Installs beside a released version instead of replacing it.
        debug { applicationIdSuffix = ".test"; versionNameSuffix = "-test" }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
        }
    }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_1_8; targetCompatibility = JavaVersion.VERSION_1_8 }
    // An encrypted list of libraries for Google Play. F-Droid does not accept it.
    dependenciesInfo { includeInApk = false; includeInBundle = false }
    lint { warningsAsErrors = true; disable += setOf("GradleDependency", "AndroidGradlePluginVersion", "OldTargetApi", "NewerVersionAvailable") }
    testOptions.unitTests { isIncludeAndroidResources = true; all { it.maxParallelForks = 2; it.maxHeapSize = "2g" } }
}

kotlin.compilerOptions.jvmTarget = JvmTarget.JVM_1_8

dependencies {
    implementation(project(":core"))
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.16.1")
}
