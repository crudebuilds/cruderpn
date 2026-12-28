import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins { alias(libs.plugins.kotlin.jvm) }

// Only allow Java library calls that every supported Android version has.
java { sourceCompatibility = JavaVersion.VERSION_1_8; targetCompatibility = JavaVersion.VERSION_1_8 }
kotlin.compilerOptions { jvmTarget = JvmTarget.JVM_1_8; freeCompilerArgs.add("-Xjdk-release=8") }
// Symja is built for Java 11, which Android's build tools translate.
configurations.matching { it.name.endsWith("lasspath") }.configureEach { attributes.attribute(TargetJvmVersion.TARGET_JVM_VERSION_ATTRIBUTE, 11) }

dependencies {
    implementation(libs.symja)
    testImplementation(kotlin("test"))
}
tasks.test {
    useJUnitPlatform()
    // SpecTest reads these.
    inputs.files(rootProject.file("SPEC.md"), fileTree(rootProject.file("app/src/test")))
}
