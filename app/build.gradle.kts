import com.mikepenz.aboutlibraries.plugin.StrictMode

plugins {
    alias(libs.plugins.aboutlibraries)
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "io.github.crudebuilds.cruderpn"
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }
    defaultConfig {
        applicationId = "io.github.crudebuilds.cruderpn"
        // Android 10. Before raising it, see "Which phones" in docs/ARCHITECTURE.md.
        minSdk = 29
        targetSdk = 37
        versionCode = 13
        versionName = "0.8-rc1"
    }
    // The key of a real release only exists where releases are made, see docs/RELEASING.md. Without it the release stays unsigned.
    val keystore = providers.environmentVariable("CRUDERPN_KEYSTORE").orNull
    if (keystore != null) {
        signingConfigs.create("release") {
            storeFile = file(keystore)
            storePassword = providers.environmentVariable("CRUDERPN_KEYSTORE_PASSWORD").get()
            keyAlias = providers.environmentVariable("CRUDERPN_KEY_ALIAS").get()
            keyPassword = providers.environmentVariable("CRUDERPN_KEY_PASSWORD").get()
        }
    }
    // Android only accepts an update signed with the same key. Everyone who has this file, which git ignores, signs the preview alike.
    val previewKey = rootProject.file("preview.jks")
    if (previewKey.exists()) signingConfigs.getByName("debug").storeFile = previewKey
    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = signingConfigs.findByName("release")
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "rules.pro")
        }
        // The release, signed for trying out. It installs beside a released version instead of replacing it.
        create("preview") {
            initWith(getByName("release"))
            applicationIdSuffix = ".test"
            versionNameSuffix = "-test"
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += "release"
        }
    }
    buildFeatures.compose = true
    // The languages the app itself speaks. The libraries bring some eighty more. Add one here along with its strings.
    androidResources.localeFilters += "en"
    compileOptions {
        // Symja needs Java 11 classes that older Android versions lack.
        isCoreLibraryDesugaringEnabled = true
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    // The app is handed out as a file, and compressed that is less than half as large. Google Play would compress it by itself.
    packaging.dex.useLegacyPackaging = true
    packaging.jniLibs.useLegacyPackaging = true
    // The licences of what is inside some libraries. For all others see "legal".
    packaging.resources.merges += setOf("META-INF/NOTICE.md", "META-INF/*-LICENSE")
    packaging.resources.excludes +=
        setOf(
            // A table for random numbers and a style checker's settings. Neither is ever read here.
            "assets/org/hipparchus/random/**",
            // Its error messages in French. It has them in English without a file, as for every other language.
            "assets/org/hipparchus/**/*_fr.utf8",
            "google_cheks.xml",
            // What libraries carry along for developers.
            "DebugProbesKt.bin",
            "META-INF/**",
            "**/README",
            "jp.ac.kobe_u.cs.cream/FUNCTIONS",
            "**/*.aut",
            "**/*.html",
            "**/*.java",
            "**/*.kotlin_builtins",
            "**/*.proto",
            "**/*.template",
            "**/*.txt",
            "**/*.xsd",
            "doc/**",
            "log4j2*",
            "org/kohsuke/args4j/**",
        )
    // An encrypted list of libraries for Google Play. F-Droid does not accept it.
    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }
    lint {
        warningsAsErrors = true
        // A new version of something else must not break an unchanged build. Dependabot proposes those, see .github/dependabot.yml.
        disable += setOf("AndroidGradlePluginVersion", "GradleDependency", "NewerVersionAvailable")
        // In a library that Symja brings along. The app has no internet permission.
        disable += "TrustAllX509TrustManager"
    }
    testOptions.unitTests {
        isIncludeAndroidResources = true
        // For tests of the state, which run without Android. The log is all they meet of it.
        isReturnDefaultValues = true
        all {
            it.maxHeapSize = "3g"
            it.maxParallelForks = (Runtime.getRuntime().availableProcessors() / 2).coerceIn(1, 3)
            it.testLogging.events("failed")
            // Keeps the pictures of the film for the README, see docs/film.sh.
            it.systemProperty("film", providers.gradleProperty("film").isPresent)
        }
    }
}

kotlin.compilerOptions.allWarningsAsErrors = true

// Everything the app is built from, for its page of licences. What a library doesn't say about itself is in the folder "legal".
aboutLibraries {
    // The texts are in "legal" too, so that every build has them, and has the same.
    offlineMode = true
    collect.configPath = rootProject.file("legal")
    export.excludeFields.addAll("Library.description", "Library.scm", "Library.funding", "Library.tag")
    license {
        // The app is under the GPL 3. A library whose licence doesn't go with that stops the build.
        strictMode = StrictMode.FAIL
        allowedLicenses.addAll(
            "Apache License 2.0",
            "BSD 3-Clause License",
            "GNU General Public License v3.0 or later",
            "GNU Lesser General Public License v2.1",
            "GNU Lesser General Public License v3.0",
            "MIT License",
            "SIL Open Font License 1.1",
        )
        // These can be had under another licence as well, which does go with it.
        allowedLicensesMap =
            mapOf(
                "EPL-1.0" to listOf("org.organicdesign:Paguro"),
                "EPL-2.0" to listOf("jakarta.annotation:jakarta.annotation-api", "org.jgrapht"),
                "GPL-2.0-CPE" to listOf("jakarta.annotation:jakarta.annotation-api"),
            )
    }
}

dependencies {
    coreLibraryDesugaring(libs.desugar)
    implementation(project(":core"))
    implementation(platform(libs.compose.bom))
    implementation(libs.bundles.compose)
    implementation(libs.aboutlibraries)
    implementation(libs.activity.compose)
    implementation(libs.core.ktx)
    implementation(libs.coroutines.android)
    implementation(libs.datastore)
    implementation(libs.latex)
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.lifecycle.viewmodel)
    implementation(libs.lifecycle.viewmodel.savedstate)
    implementation(libs.serialization.json)

    testImplementation(testFixtures(project(":core")))
    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.compose.ui.test)
    testImplementation(libs.coroutines.test)
    testImplementation(libs.espresso.core)
    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    debugImplementation(libs.compose.ui.test.manifest)
}
