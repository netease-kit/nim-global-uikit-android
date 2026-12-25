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
    namespace = "com.netease.yunxin.kit.im.contact"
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

// Contact UI dependencies.
dependencies {
    // Share the core theme and SDK types with the contact UI.
    api(project(":chatcore"))

    // Provides the shared UI utilities used by contact screens.
    api("com.netease.yunxin.kit.common:common-ui:1.9.0")

    implementation("androidx.compose.ui:ui:1.11.0")
    implementation("androidx.compose.material3:material3:1.3.1")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.activity:activity-compose:1.9.3")

    // Use the published image picker library for avatar selection.
    implementation("com.netease.yunxin.kit.common:common-picturechoose:1.1.0")

    testImplementation("junit:junit:4.13.2")
}
