plugins {
    alias(libs.plugins.android.application)
    kotlin("android")
    alias(libs.plugins.kotlin.compose)
    kotlin("kapt")
    id("com.google.gms.google-services")
}

android {
    namespace = "com.almamun252.nikhuthisab"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.almamun252.nikhuthisab"
        minSdk = 26
        targetSdk = 35
        versionCode = 5
        versionName = "4.4.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    kotlinOptions {
        jvmTarget = "11"
    }

    buildFeatures {
        compose = true
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true // Robolectric tests need the app's resources
        }
    }

    // 🔥 এখানে packaging ব্লকটি যুক্ত করা হয়েছে DEPENDENCIES এরর ঠিক করার জন্য
    packaging {
        resources {
            excludes += "META-INF/DEPENDENCIES"
            excludes += "META-INF/LICENSE"
            excludes += "META-INF/LICENSE.txt"
            excludes += "META-INF/license.txt"
            excludes += "META-INF/NOTICE"
            excludes += "META-INF/NOTICE.txt"
            excludes += "META-INF/notice.txt"
            excludes += "META-INF/ASL2.0"
        }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)

    implementation("androidx.datastore:datastore-preferences:1.0.0")

    // --- Navigation Compose ---
    implementation("androidx.navigation:navigation-compose:2.8.0")

    // --- Room Database ---
    val roomVersion = "2.7.0"
    implementation("androidx.room:room-runtime:$roomVersion")
    implementation("androidx.room:room-ktx:$roomVersion")
    add("kapt", "androidx.room:room-compiler:$roomVersion")

    // --- YCharts Library (নতুন ডোনাট চার্টের জন্য যোগ করা হলো) ---
    implementation("co.yml:ycharts:2.1.0")

    // --- Vico Charts ---
    implementation("com.patrykandpatrick.vico:compose-m3:1.15.0")
    implementation("com.patrykandpatrick.vico:core:1.15.0")

    //--- for icons
    implementation("androidx.compose.material:material-icons-extended")

    //--- for Notifications
    implementation("androidx.work:work-runtime-ktx:2.9.0")

    testImplementation(libs.junit)
    testImplementation("org.robolectric:robolectric:4.14.1")
    testImplementation("androidx.test:core:1.6.1")
    testImplementation("androidx.work:work-testing:2.9.0")
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)

    // Firebase (BOM)
    implementation(platform("com.google.firebase:firebase-bom:32.8.1"))

    // Firebase Authentication
    implementation("com.google.firebase:firebase-auth")

    // For Coroutines .await() error fix
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.7.3")

    implementation("io.coil-kt:coil-compose:2.6.0")

    implementation("androidx.appcompat:appcompat:1.6.1")

    // --- Google Sign-In & Drive Backup Dependencies ---
    // Google Sign-In
    implementation("com.google.android.gms:play-services-auth:21.0.0")

    // Google Drive API & API Client
    implementation("com.google.api-client:google-api-client-android:1.33.0")
    implementation("com.google.apis:google-api-services-drive:v3-rev20220815-2.0.0") {
        exclude(group = "org.apache.httpcomponents")
    }

    // Gson Factory (JSON এর জন্য)
    implementation("com.google.http-client:google-http-client-gson:1.42.3")
    implementation("com.google.code.gson:gson:2.10.1")
}