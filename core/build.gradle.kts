import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins { kotlin("jvm") }

// Only allow Java library calls that every supported Android version has.
java { sourceCompatibility = JavaVersion.VERSION_1_8; targetCompatibility = JavaVersion.VERSION_1_8 }
kotlin.compilerOptions { jvmTarget = JvmTarget.JVM_1_8; freeCompilerArgs.add("-Xjdk-release=8") }

dependencies { testImplementation(kotlin("test")) }
tasks.test { useJUnitPlatform() }
