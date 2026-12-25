/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

plugins {
    id("com.android.library")
    kotlin("android")
    kotlin("plugin.compose")
    kotlin("plugin.serialization")
}

android {
    compileSdk = 35
    ndkVersion = "23.1.7779620"

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_1_8
        targetCompatibility = JavaVersion.VERSION_1_8
    }

    defaultConfig {
        minSdk = 23
        targetSdk = 33
        consumerProguardFiles("consumer-rules.pro")
    }
    namespace = "com.netease.yunxin.kit.chatcore"
    // Enable BuildConfig because NIMLog reads BuildConfig.DEBUG in this library.
    buildFeatures {
        compose = true
        buildConfig = true
    }
    kotlinOptions {
        jvmTarget = JavaVersion.VERSION_1_8.toString()
    }

    // Compose lint policy. Errors fail the build; warnings remain visible without blocking it.
    lint {
        htmlReport = true
        textReport = true

        abortOnError = true

        warningsAsErrors = false

        checkDependencies = false

        // Enforce API and state-safety rules for Composable code.
        error += listOf(
            "ModifierParameter",
            "ComposableNaming",
            "ComposableLambdaParameterNaming",
            "ComposableLambdaParameterPosition",
            "ModifierFactoryReturnType",
            "ModifierFactoryExtensionFunction",
            "CompositionLocalNaming",
            "UnrememberedMutableState",
            "MutableCollectionMutableState",
            "AutoboxingStateCreation",
            "UnnecessaryComposedModifier"
        )

        // Report stricter style rules without failing the build.
        warning += listOf(
            "InvalidColorHexValue",
            "MissingColorAlphaChannel",
            "OpaqueUnitKey",
            "FrequentlyChangedStateReadInComposition",
            "ReturnFromAwaitPointerEventScope",
            "MultipleAwaitPointerEventScopes"
        )

    }
}

// SDK and shared runtime dependencies.
dependencies {
    // Expose NIM SDK types to the UI modules; SDK calls remain pass-through.
    api("com.netease.nimlib:basesdk:10.11.1")

    // Keep the SDK's search and push APIs available to downstream modules.
    api("com.netease.nimlib:lucene:10.11.1")
    api("com.netease.nimlib:push:10.11.1")

    api("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.7.3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.7.3")

    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.6.2")

    implementation("androidx.compose.ui:ui:1.11.0")
    implementation("androidx.compose.ui:ui-tooling:1.11.0")
    implementation("androidx.compose.material3:material3:1.3.1")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")

    // Shared avatar loading is kept in chatcore for all UI modules.
    implementation("com.github.bumptech.glide:glide:4.13.1")

    api("androidx.appcompat:appcompat:1.6.1")

    testImplementation("junit:junit:4.13.2")
}
