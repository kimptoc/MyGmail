fun getProperty(file: java.io.File, key: String): String? {
    if (!file.exists()) {
        return null
    }
    for (line in file.readLines()) {
        val parts = line.split("=", limit = 2)
        if (parts.size == 2 && parts[0].trim() == key) {
            return parts[1].trim()
        }
    }
    return null
}

plugins {
    kotlin("multiplatform")
    kotlin("native.cocoapods")
    kotlin("plugin.serialization")
    id("com.android.library")
}

kotlin {
    applyDefaultHierarchyTemplate()

    androidTarget {
        compilations.all {
            kotlinOptions {
                jvmTarget = "1.8"
            }
        }
    }

    val iosTargets = listOf(
        iosX64(),
        iosArm64(),
        iosSimulatorArm64()
    )

    iosTargets.forEach { iosTarget ->
        iosTarget.binaries.framework {
            baseName = "shared"
            isStatic = false
        }

        // Configure compiler options to find CocoaPods frameworks
        iosTarget.compilations.getByName("main") {
            cinterops {
                // Framework search paths will be configured by CocoaPods
            }
        }
    }

    sourceSets {
        commonMain.dependencies {
            // Coroutines
            implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.7.3")

            // Serialization
            implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.6.2")

            // Ktor for networking
            implementation("io.ktor:ktor-client-core:2.3.7")
            implementation("io.ktor:ktor-client-content-negotiation:2.3.7")
            implementation("io.ktor:ktor-serialization-kotlinx-json:2.3.7")
            implementation("io.ktor:ktor-client-logging:2.3.7")
            implementation("io.ktor:ktor-client-auth:2.3.7")

            // DateTime
            implementation("org.jetbrains.kotlinx:kotlinx-datetime:0.5.0")
        }

        androidMain.dependencies {
            implementation("io.ktor:ktor-client-android:2.3.7")

            // Google Sign-In
            implementation("com.google.android.gms:play-services-auth:20.7.0")

            // Google API Client for Gmail
            implementation("com.google.api-client:google-api-client-android:2.2.0") {
                exclude(group = "org.apache.httpcomponents")
                exclude(module = "guava-jdk5")
            }
            implementation("com.google.apis:google-api-services-gmail:v1-rev20220404-2.0.0") {
                exclude(group = "org.apache.httpcomponents")
                exclude(module = "guava-jdk5")
            }

            // Coroutines Play Services
            implementation("org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.7.3")

            // DataStore for preferences
            implementation("androidx.datastore:datastore-preferences:1.0.0")
        }

        iosMain.dependencies {
            implementation("io.ktor:ktor-client-darwin:2.3.7")
        }
    }

    cocoapods {
        summary = "Shared library for MyGmail"
        homepage = "https://github.com/your-repo/MyGmail"
        version = "1.0"
        ios.deploymentTarget = "14.1"
        framework {
            baseName = "shared"
            isStatic = false
        }
        podfile = project.file("../iosApp/Podfile")

        // Declare CocoaPods dependencies
        pod("GoogleSignIn")
    }

    // Reading properties and generating secrets
    val iosLocalPropertiesFile = rootProject.file("ios.local.properties")
    val iosClientId = getProperty(iosLocalPropertiesFile, "IOS_GOOGLE_CLIENT_ID") ?: ""

    tasks.register("generateSecrets") {
        val secretsFile = file("$buildDir/generated/secrets/ios/main/com/mygmail/shared/Secrets.kt")
        outputs.file(secretsFile)
        doLast {
            secretsFile.parentFile.mkdirs()
            secretsFile.writeText("""
                package com.mygmail.shared

                object Secrets {
                    val IOS_GOOGLE_CLIENT_ID = "$iosClientId"
                }
            """.trimIndent())
        }
    }

    sourceSets.getByName("iosMain").kotlin.srcDirs("$buildDir/generated/secrets/ios/main")

    // Configure task dependencies for both JVM and Native compilation
    tasks.configureEach {
        if (name.startsWith("compileKotlinIos") || name == "compileIosMainKotlinMetadata") {
            dependsOn("generateSecrets")
        }
    }
}

android {
    namespace = "com.mygmail.shared"
    compileSdk = 34

    defaultConfig {
        minSdk = 24
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_1_8
        targetCompatibility = JavaVersion.VERSION_1_8
    }
}
