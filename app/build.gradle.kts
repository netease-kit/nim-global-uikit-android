/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 *
 * Independent overseas Compose demo application.
 */

plugins {
    id("com.android.application")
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
    namespace = "com.netease.yunxin.kit.im.os.demo"

    defaultConfig {
        applicationId = "com.netease.yunxin.kit.im.os.demo"
        minSdk = 23
        targetSdk = 34
        versionCode = 1
        versionName = "1.0.0"
    }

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
            "ComposableModifierFactory",
            "InvalidColorHexValue",
            "MissingColorAlphaChannel",
            "OpaqueUnitKey",
            "FrequentlyChangedStateReadInComposition",
            "ReturnFromAwaitPointerEventScope",
            "MultipleAwaitPointerEventScopes"
        )

    }
}

// Application dependencies.
dependencies {
    // Assemble the overseas demo from the new Compose UI modules.
    implementation(project(":chatcore"))
    implementation(project(":ui-conversation"))
    implementation(project(":ui-contact"))
    implementation(project(":ui-chat"))

    // Let call-ui bring its own compatible corekit; do not add a duplicate XKit implementation in demo.
    implementation("com.netease.yunxin.kit.call:call-ui:4.8.9")
    implementation("com.netease.nimlib:avsignalling:10.11.1")

    // Restore the shared UI classes excluded from the call SDK dependency graph.
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.compose.ui:ui:1.11.0")
    implementation("androidx.compose.material3:material3:1.3.1")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.6.2")
}
