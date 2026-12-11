plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "cz.meteostanice.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "cz.meteostanice.app"
        minSdk = 26 // Android 8.0
        targetSdk = 35
        // Číslo sestavení z GitHub Actions; lokálně 1.
        val run = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 1
        versionCode = run
        versionName = "0.2.$run"
        val sha = System.getenv("GITHUB_SHA")?.take(7) ?: "lokální"
        buildConfigField("String", "GIT_SHA", "\"$sha\"")
        // Jen 64bit ARM (Samsung A56) – mapa MapLibre má velké nativní knihovny.
        ndk {
            abiFilters += "arm64-v8a"
            // Pro emulátor v GitHubu (náhledová stránka) i x86_64: ./gradlew -Pemulator ...
            if (project.hasProperty("emulator")) abiFilters += "x86_64"
        }
    }

    // Dvě oddělené aplikace ze stejného kódu:
    //  telefon – původní aplikace (Samsung A56), beze změny ID i minima Android 8,
    //  tablet  – jen pro Asus ZenPad 3S 10 s Androidem 7.0, vlastní ID → jde mít vedle telefonní.
    flavorDimensions += "zarizeni"
    productFlavors {
        create("telefon") {
            dimension = "zarizeni"
            buildConfigField("String", "RELEASE_TAG", "\"nejnovejsi\"")
            buildConfigField("String", "APK_NAME", "\"meteostanice.apk\"")
            buildConfigField("int", "DEFAULT_REFRESH_MINUTES", "5")
        }
        create("tablet") {
            dimension = "zarizeni"
            applicationIdSuffix = ".tablet"
            minSdk = 24 // Android 7.0
            // Android 7 na tabletu může běžet jako 32bit (neověřeno) → i 32bit knihovny mapy.
            ndk { abiFilters += "armeabi-v7a" }
            buildConfigField("String", "RELEASE_TAG", "\"tablet\"")
            buildConfigField("String", "APK_NAME", "\"meteostanice-tablet.apk\"")
            buildConfigField("int", "DEFAULT_REFRESH_MINUTES", "10")
        }
    }

    signingConfigs {
        // Pevny ladici klic v repozitari: kazde nove APK jde nainstalovat
        // pres predchozi verzi bez odinstalace. Neni urcen pro Google Play.
        getByName("debug") {
            storeFile = rootProject.file("debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
        // java.time apod. i pro Android 7 (tablet); na Androidu 8+ se používá systémová verze.
        isCoreLibraryDesugaringEnabled = true
    }
    // Kontrola, že kód nepoužívá nic novějšího než minimum (hlavně Android 7 u tabletu).
    lint {
        checkOnly += "NewApi"
        abortOnError = true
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
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui-tooling-preview")
    debugImplementation("androidx.compose.ui:ui-tooling")

    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    implementation("androidx.datastore:datastore-preferences:1.1.1")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("androidx.work:work-runtime-ktx:2.10.0")
    implementation("org.maplibre.gl:android-sdk:11.8.0")

    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs:2.1.3")

    testImplementation("junit:junit:4.13.2")
    // skutečná implementace org.json pro testy mimo Android
    testImplementation("org.json:json:20240303")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.9.0")
}
