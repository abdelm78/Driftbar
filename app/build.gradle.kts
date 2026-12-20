plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "fr.driftbar"
    compileSdk = 35

    defaultConfig {
        applicationId = "fr.driftbar"
        minSdk = 28
        targetSdk = 35
        versionCode = 2
        versionName = "2.0"
    }

    // Clé fixe : chaque build GitHub peut s'installer par-dessus le précédent
    signingConfigs {
        create("driftbar") {
            storeFile = file("driftbar-debug.keystore")
            storePassword = "android"
            keyAlias = "driftbar"
            keyPassword = "android"
        }
    }
    buildTypes {
        debug { signingConfig = signingConfigs.getByName("driftbar") }
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("driftbar")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("com.google.android.material:material:1.12.0")
    implementation("androidx.recyclerview:recyclerview:1.3.2")
    // Permet d'appeler l'API cachée setLaunchWindowingMode (mode fenêtre libre)
    implementation("org.lsposed.hiddenapibypass:hiddenapibypass:4.3")
}
