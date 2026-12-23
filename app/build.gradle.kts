plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

// Release signing is configured entirely from the environment in CI.
// Never commit a keystore or credentials to this repository.
val releaseKeystoreFile = System.getenv("ANDROID_KEYSTORE_FILE")
val releaseKeystorePassword = System.getenv("ANDROID_KEYSTORE_PASSWORD")
val releaseKeyAlias = System.getenv("ANDROID_KEY_ALIAS")
val releaseKeyPassword = System.getenv("ANDROID_KEY_PASSWORD")
// Passing -PallowUnsignedRelease=true builds an unsigned release APK without
// signing secrets. Normal release builds do not set it, so missing signing
// secrets still fail.
val allowUnsignedRelease = providers.gradleProperty("allowUnsignedRelease").orNull == "true"

// Frozen for the first public release. Bump both together when starting a new release line.
val appVersionName = "1.0.0"
val appVersionCode = 10000

val missingReleaseSigning = buildList {
    val keystore = releaseKeystoreFile
    if (keystore == null || keystore.isBlank() ||
        !file(keystore).isFile || file(keystore).length() == 0L
    ) {
        add("ANDROID_KEYSTORE_FILE")
    }
    if (releaseKeystorePassword.isNullOrBlank()) add("ANDROID_KEYSTORE_PASSWORD")
    if (releaseKeyAlias.isNullOrBlank()) add("ANDROID_KEY_ALIAS")
    if (releaseKeyPassword.isNullOrBlank()) add("ANDROID_KEY_PASSWORD")
}

// Never let a release build run without complete signing configuration.
gradle.taskGraph.whenReady {
    if (!allowUnsignedRelease && missingReleaseSigning.isNotEmpty() &&
        gradle.taskGraph.allTasks.any { it.name.contains("Release") }
    ) {
        throw GradleException(
            "Release builds require signing, but these environment variables are missing: " +
                missingReleaseSigning.joinToString() +
                ". Set the ANDROID_KEYSTORE_* variables. Unsigned release builds are not allowed."
        )
    }
}

android {
    namespace = "com.materialapps.calc"
    compileSdk {
        version = release(37) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "com.materialapps.calc"
        minSdk = 26
        targetSdk = 37
        versionCode = appVersionCode
        versionName = appVersionName
    }

    signingConfigs {
        if (!allowUnsignedRelease) {
            create("release") {
                releaseKeystoreFile?.let { storeFile = file(it) }
                storePassword = releaseKeystorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            if (!allowUnsignedRelease) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }

    dependenciesInfo {
        // Keep AGP's dependency metadata signing block out of APKs/bundles.
        includeInApk = false
        includeInBundle = false
    }

    lint {
        abortOnError = true
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2026.11.01")
    implementation(composeBom)

    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    // MaterialKolor's Kotlin port of Google's Material Color Utilities (MIT wrapper, Apache-2.0 engine; HCT / SchemeTonalSpot).
    implementation("com.materialkolor:material-color-utilities:2.1.1")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.11.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.11.0")

    testImplementation("junit:junit:4.13.2")
}
