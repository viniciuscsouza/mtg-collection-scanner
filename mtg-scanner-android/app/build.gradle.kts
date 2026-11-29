plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "com.mtgscanner"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.mtgscanner"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        debug {
            // debug keeps the recognition simulation hook available
            buildConfigField("boolean", "SIMULATION", "true")
        }
        release {
            isMinifyEnabled = false
            buildConfigField("boolean", "SIMULATION", "false")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        buildConfig = true
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.mlkit.text.recognition)

    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.junit)
}
