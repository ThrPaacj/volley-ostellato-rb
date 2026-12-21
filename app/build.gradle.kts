plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
}

import java.util.Properties

// Release / Play App Signing upload keystore configuration: keep keystore +
// passwords out of git (`*.jks`/`*.keystore`/`local.properties` are gitignored).
// Add to local.properties or pass via VOLLEY_KEYSTORE_* env vars:
//   volley.keystore.path=/path/to/volley-upload.jks
//   volley.keystore.password=...
//   volley.key.alias=volley
//   volley.key.password=...
// Without it, assembleRelease / bundleRelease stay unsigned.
val volleyLocalProps = Properties()
run {
    val propsFile = rootProject.file("local.properties")
    if (propsFile.exists()) propsFile.inputStream().use { stream -> volleyLocalProps.load(stream) }
}
fun volleySecret(prop: String, env: String): String? =
    project.findProperty(prop)?.toString()?.takeIf { it.isNotBlank() }
        ?: volleyLocalProps.getProperty(prop)?.takeIf { it.isNotBlank() }
        ?: System.getenv(env)?.takeIf { it.isNotBlank() }

val appVersionCode = volleySecret("volley.versionCode", "VOLLEY_VERSION_CODE")?.toIntOrNull() ?: 10001
val appVersionName = volleySecret("volley.versionName", "VOLLEY_VERSION_NAME") ?: "1.0.1"

android {
    namespace = "it.volley.ostellato"
    compileSdk = 35

    signingConfigs {
        val keystorePath = volleySecret("volley.keystore.path", "VOLLEY_KEYSTORE_PATH")
        if (keystorePath != null && file(keystorePath).exists()) {
            create("volleyRelease") {
                storeFile = file(keystorePath)
                storePassword = volleySecret("volley.keystore.password", "VOLLEY_KEYSTORE_PASSWORD")
                keyAlias = volleySecret("volley.key.alias", "VOLLEY_KEY_ALIAS")
                keyPassword = volleySecret("volley.key.password", "VOLLEY_KEY_PASSWORD")
            }
        }
    }

    defaultConfig {
        applicationId = "it.volley.ostellato"
        minSdk = 29
        targetSdk = 35
        versionCode = appVersionCode
        versionName = appVersionName

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
        }
    }

    ksp {
        // Export the Room schema JSON (committed) so schema changes stay diffable.
        arg("room.schemaLocation", "$projectDir/schemas")
    }

    buildTypes {
        release {
            // Google Play Store production optimizations (R8 shrink + resource shrinking).
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            ndk {
                debugSymbolLevel = "SYMBOL_TABLE"
            }
            // Signed with upload key when volleyRelease is configured above, else unsigned.
            signingConfigs.findByName("volleyRelease")?.let { signingConfig = it }
        }
    }

    // Android App Bundle (.aab) split configuration for Google Play distribution.
    bundle {
        language {
            enableSplit = false
        }
        density {
            enableSplit = true
        }
        abi {
            enableSplit = true
        }
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.09.00")
    implementation(composeBom)
    androidTestImplementation(composeBom)

    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.5")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.5")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.5")
    implementation("androidx.activity:activity-compose:1.9.2")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")

    // Room (SQLite) — schema mirrors volley/app/db.py; seed via createFromAsset.
    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    ksp("androidx.room:room-compiler:2.6.1")

    // FIPAV refresh: OkHttp fetch + Jsoup parse, mirrors volley/app/scrape.py.
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("org.jsoup:jsoup:1.24.1")

    // Team logos (FIPAV thumbnails, Coil disk cache for offline).
    implementation("io.coil-kt:coil-compose:2.6.0")

    testImplementation("junit:junit:4.13.2")
    // DAO tests run on the JVM via Robolectric (no emulator needed).
    testImplementation("androidx.room:room-testing:2.6.1")
    testImplementation("androidx.test:core:1.6.1")
    testImplementation("org.robolectric:robolectric:4.14.1")
    // Assert the fetch layer sends a browser UA without hitting live FIPAV.
    testImplementation("com.squareup.okhttp3:mockwebserver:4.12.0")
    // ViewModel tests: control Dispatchers.Main via TestDispatcher (no emulator).
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.8.1")
    debugImplementation("androidx.compose.ui:ui-tooling")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
