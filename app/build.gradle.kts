plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

val buildNumber = (project.findProperty("buildNumber") as String?)?.toIntOrNull() ?: 1
val keystorePath: String? = System.getenv("AB_KEYSTORE")

android {
    namespace = "com.thousandlabs.allblue"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.thousandlabs.allblue"
        minSdk = 26
        targetSdk = 35
        versionCode = buildNumber
        versionName = "1.$buildNumber"
        vectorDrawables { useSupportLibrary = true }
        // téléphones Android actuels uniquement : appli plus légère
        ndk { abiFilters += (project.findProperty("abi") as String?)?.split(",") ?: listOf("arm64-v8a", "armeabi-v7a") }
    }

    signingConfigs {
        create("release") {
            if (keystorePath != null) {
                storeFile = file(keystorePath)
                storePassword = System.getenv("AB_STORE_PASSWORD")
                keyAlias = System.getenv("AB_KEY_ALIAS")
                keyPassword = System.getenv("AB_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = if (keystorePath != null) signingConfigs.getByName("release") else signingConfigs.getByName("debug")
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
    packaging {
        resources { excludes += "/META-INF/{AL2.0,LGPL2.1}" }
    }
    lint {
        abortOnError = false
        checkReleaseBuilds = false
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.10.01")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.compose.foundation:foundation")

    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
    implementation("androidx.exifinterface:exifinterface:1.3.7")
    implementation("androidx.work:work-runtime-ktx:2.9.1")

    // Moteur d'édition PDF (licence Apache 2.0) ; l'affichage utilise le moteur intégré à Android (PDFium)
    implementation("com.tom-roush:pdfbox-android:2.0.27.0")

    // Reconnaissance du texte (OCR) hors ligne, modèle intégré à l'appli
    implementation("com.google.mlkit:text-recognition:16.0.1")
    // Scanner de documents (détection des bords, recadrage, filtres) : module Google téléchargé à la première utilisation
    implementation("com.google.android.gms:play-services-mlkit-document-scanner:16.0.0-beta1")
}
