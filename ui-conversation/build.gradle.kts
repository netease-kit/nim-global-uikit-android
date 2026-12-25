/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

plugins {
    id("com.android.library")
    kotlin("android")
    kotlin("plugin.compose")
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
    namespace = "com.netease.yunxin.kit.im.conversation"
    // Compose is enabled for all UI surfaces in this module.
    buildFeatures {
        compose = true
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

// Conversation UI dependencies.
dependencies {
    // Share the core theme, SDK types, and message store with the conversation UI.
    api(project(":chatcore"))

    implementation("androidx.compose.ui:ui:1.11.0")
    implementation("androidx.compose.material3:material3:1.3.1")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    // BackHandler supports system back in bottom-sheet flows.
    implementation("androidx.activity:activity-compose:1.9.3")
    // Reuse the project's existing image loading engine instead of adding another one.
    implementation("com.github.bumptech.glide:glide:4.13.1")

    testImplementation("junit:junit:4.13.2")
}
