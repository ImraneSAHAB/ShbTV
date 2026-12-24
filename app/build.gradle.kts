plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

// Clé de signature : fournie par l'environnement (CI ou poste local), jamais dans le dépôt.
val cheminCle: String? = System.getenv("SHBTV_CLE")
val numero = (System.getenv("SHBTV_VERSION") ?: "0.4.1").removePrefix("v")

android {
    namespace = "fr.isahab.shbtv"
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }

    defaultConfig {
        applicationId = "fr.isahab.shbtv"
        minSdk = 24
        targetSdk = 36
        versionName = numero
        versionCode = numero.substringBefore('-').split('.').fold(0) { n, m -> n * 1000 + m.toInt() }
        buildConfigField("String", "DEPOT_MAJ", "\"${System.getenv("SHBTV_DEPOT_MAJ") ?: "ImraneSAHAB/ShbTV"}\"")
    }

    signingConfigs {
        if (cheminCle != null) create("officielle") {
            storeFile = file(cheminCle)
            storePassword = System.getenv("SHBTV_CLE_MDP")
            keyAlias = "shbtv"
            keyPassword = System.getenv("SHBTV_CLE_MDP")
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            signingConfig = signingConfigs.findByName("officielle") ?: signingConfigs.getByName("debug")
        }
    }

    // La playlist de test, la même que sur PC.
    sourceSets["main"].assets.directories.add("../exemples")

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    testOptions.unitTests.isIncludeAndroidResources = true
}

dependencies {
    implementation(project(":core"))
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.foundation)
    implementation(libs.activity.compose)
    implementation(libs.media3.exoplayer)
    implementation(libs.media3.hls)
    implementation(libs.media3.ui)
    implementation(libs.coil.compose)
    implementation(libs.coil.okhttp)

    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.compose.ui.test)
    debugImplementation(libs.compose.ui.test.manifest)
}
