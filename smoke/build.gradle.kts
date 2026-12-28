plugins {
    alias(libs.plugins.android.test)
}

android {
    namespace = "io.github.crudebuilds.cruderpn.smoke"
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }
    defaultConfig {
        minSdk = 29
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    targetProjectPath = ":app"
    // Runs in a process of its own, so that it can end the app and start it again.
    experimentalProperties["android.experimental.self-instrumenting"] = true
    buildTypes {
        // The same as the app's: minified, as it goes out.
        create("preview") {
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += "release"
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

kotlin.compilerOptions.allWarningsAsErrors = true

// The other kinds of build have nothing to add.
androidComponents.beforeVariants { it.enable = it.buildType == "preview" }

dependencies {
    implementation(libs.junit)
    implementation(libs.test.ext.junit)
    implementation(libs.test.runner)
    implementation(libs.uiautomator)
}
