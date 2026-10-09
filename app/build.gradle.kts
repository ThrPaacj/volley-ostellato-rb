plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
}

import java.util.Properties

// Optional release signing (Session 7): keep the keystore + passwords out of
// git (`*.jks`/`*.keystore`/`local.properties` are gitignored). Create once
// with keytool (see README), then add to local.properties:
//   volley.keystore.path=C\:\\Users\\you\\volley-release.jks
//   volley.keystore.password=...
//   volley.key.alias=volley
//   volley.key.password=...
// (env VOLLEY_KEYSTORE_PATH/PASSWORD, VOLLEY_KEY_ALIAS/PASSWORD work too).
// Without it, assembleRelease stays unsigned.
val volleyLocalProps = Properties()
run {
    val propsFile = rootProject.file("local.properties")
    if (propsFile.exists()) propsFile.inputStream().use { stream -> volleyLocalProps.load(stream) }
}
fun volleySecret(prop: String, env: String): String? =
    volleyLocalProps.getProperty(prop)?.takeIf { value: String -> value.isNotBlank() }
        ?: System.getenv(env)?.takeIf { value: String -> value.isNotBlank() }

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
        versionCode = 1
        versionName = "0.1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
        }
    }

    ksp {
        // Export the Room schema JSON (committed) so Sessions 4+ can diff
        // schema changes; also silences Room's missing-schemaLocation warning.
        arg("room.schemaLocation", "$projectDir/schemas")
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            // Signed when volleyRelease is configured above, else unsigned.
            signingConfigs.findByName("volleyRelease")?.let { signingConfig = it }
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

    // FIPAV refresh (Session 4): OkHttp fetch + Jsoup parse, mirrors volley/app/scrape.py.
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("org.jsoup:jsoup:1.17.2")

    // Session 12: team logos (40px FIPAV thumbnails, Coil disk cache for offline).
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
