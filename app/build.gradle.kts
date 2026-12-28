plugins {
    alias(libs.plugins.android)
    alias(libs.plugins.compose)
}

android {
    namespace = "org.stylorpn"
    compileSdk { version = release(37) { minorApiLevel = 1 } }
    defaultConfig {
        applicationId = "org.stylorpn"
        minSdk = 26
        targetSdk = 36
        versionCode = 4
        versionName = "0.3.1"
    }
    buildTypes {
        debug { applicationIdSuffix = ".debug"; versionNameSuffix = "-debug" }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "rules.pro")
        }
        // The release, signed for trying out. It installs beside a released version instead of replacing it.
        create("preview") {
            initWith(getByName("release"))
            applicationIdSuffix = ".test"; versionNameSuffix = "-test"
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += "release"
        }
    }
    buildFeatures.compose = true
    compileOptions {
        // Symja needs Java 11 classes that older Android versions lack.
        isCoreLibraryDesugaringEnabled = true
        sourceCompatibility = JavaVersion.VERSION_11; targetCompatibility = JavaVersion.VERSION_11
    }
    // The first two are a table for random numbers and a style checker's settings. Neither is ever read here.
    packaging.resources.excludes += setOf("assets/org/hipparchus/random/**", "google_cheks.xml", "META-INF/**", "**/*.xsd", "**/*.proto", "log4j2*", "**/*.java", "**/*.html", "doc/**", "**/*.txt", "**/*.aut")
    // An encrypted list of libraries for Google Play. F-Droid does not accept it.
    dependenciesInfo { includeInApk = false; includeInBundle = false }
    lint { warningsAsErrors = true; disable += setOf("GradleDependency", "AndroidGradlePluginVersion", "OldTargetApi", "NewerVersionAvailable", "TrustAllX509TrustManager") }
    testOptions.unitTests { isIncludeAndroidResources = true; all { it.maxHeapSize = "3g" } }
}

dependencies {
    coreLibraryDesugaring(libs.desugar)
    implementation(project(":core"))
    implementation(platform(libs.compose.bom))
    implementation(libs.material3)
    implementation(libs.activity)
    implementation(libs.latex)
    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.compose.test)
    debugImplementation(libs.compose.test.manifest)
}
