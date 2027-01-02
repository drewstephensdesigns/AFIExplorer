/*
 * // Copyright (c) 2021 Andrew Stephens. All rights reserved.
 * // Licensed under the MIT License. See LICENSE file in the project root for full license information.
 */

import com.android.build.api.dsl.ApplicationExtension
import com.android.build.api.variant.ApplicationAndroidComponentsExtension

plugins {
    base
    alias(libs.plugins.android.application)
    //alias(libs.plugins.kotlin.android)
    alias(libs.plugins.ksp)
    alias(libs.plugins.google.services)
    alias(libs.plugins.firebase.crashlytics)
    id("com.google.android.gms.oss-licenses-plugin")
}

// CI/CD versioning
val baseCode = 42
val runNumber = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 0

val releaseVersionCode = baseCode + runNumber
val releaseVersionName = "2.1.${6 + runNumber}($runNumber)"

base {
    archivesName.set("AFIExplorer-v$releaseVersionName")
}

extensions.configure<ApplicationExtension> {
    namespace = "com.drewcodesit.afiexplorer"
    compileSdk = 37

    defaultConfig {
        applicationId = "io.github.drewstephenscoding.afiexplorer"
        minSdk = 24
        targetSdk = 37

        versionCode = releaseVersionCode
        versionName = releaseVersionName

        vectorDrawables.useSupportLibrary = true
    }

    buildTypes {
        getByName("debug") {
            isDebuggable = true
            resValue("bool", "FIREBASE_ANALYTICS_DEACTIVATED", "true")
        }

        getByName("release") {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            resValue("bool", "FIREBASE_ANALYTICS_DEACTIVATED", "false")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        viewBinding = true
        buildConfig = true
        resValues = true
    }

    sourceSets {
        getByName("androidTest"){
            assets{
                directories.add(file("$projectDir/schemas").toString())
            }
        }
    }

    packaging {
        resources {
            excludes += setOf("/META-INF/{AL2.0,LGPL2.1}")
        }
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}
@Suppress("UnstableApiUsage")
extensions.configure<ApplicationAndroidComponentsExtension>("androidComponents") {
    onVariants { variant ->

        val buildType = variant.buildType

        variant.outputs.forEach { output ->

            val versionName = output.versionName.get()
            val versionCode = output.versionCode.get()

            output.outputFileName.set(
                "AFIExplorer-v$versionName($versionCode)-$buildType.apk"
            )
        }
    }
}

// Versioned release bundle
val releaseBundleDirectory = layout.buildDirectory.dir("outputs/bundle/release")

tasks.register<Copy>("copyReleaseBundle") {
    group = "build"
    description = "Creates a versioned AFI Explorer release bundle"

    from(releaseBundleDirectory) {
        include("app-release.aab")
        rename(
            "app-release.aab",
            "AFIExplorer-v$releaseVersionName($releaseVersionCode)-release.aab"
        )
    }

    into(releaseBundleDirectory)
}

dependencies {
    implementation(fileTree(mapOf("dir" to "libs", "include" to listOf("*.jar"))))

    // Core / AndroidX
    implementation(libs.kotlin.stdlib)
    implementation(libs.appcompat)
    implementation(libs.material)
    implementation(libs.constraintlayout)
    implementation(libs.pdfbox.android)
    implementation(libs.recyclerview)
    implementation(libs.preference.ktx)
    implementation(libs.browser)
    implementation(libs.swiperefreshlayout)

    // Retrofit
    implementation(libs.retrofit)
    implementation(libs.converter.gson)

    // Room
    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    implementation(libs.datastore.preferences)
    implementation(libs.google.firebase.firestore.ktx)
    implementation(libs.work.runtime.ktx)
    ksp(libs.room.compiler)

    // Lifecycle
    implementation(libs.lifecycle.runtime.ktx)
    implementation(libs.lifecycle.livedata.ktx)
    implementation(libs.lifecycle.viewmodel.ktx)

    // Navigation
    implementation(libs.navigation.fragment.ktx)
    implementation(libs.navigation.ui.ktx)

    // Firebase
    implementation(libs.firebase.analytics)
    implementation(libs.firebase.crashlytics)

    // UI / Misc
    implementation(libs.toasty)
    implementation(libs.oss.licenses)

    // Animations
    implementation(libs.android.lottie)
}