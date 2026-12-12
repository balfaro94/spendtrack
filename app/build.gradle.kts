plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

val secreto = (System.getenv("MISGASTOS_SECRETO") ?: "").replace("\\", "\\\\").replace("\"", "\\\"")
val runNumber = (System.getenv("GITHUB_RUN_NUMBER") ?: "1").toInt()

android {
    namespace = "com.boris.gastos"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.boris.gastos"
        minSdk = 26
        targetSdk = 34
        versionCode = runNumber
        versionName = "1.0.$runNumber"
        buildConfigField("String", "SECRETO", "\"$secreto\"")
    }

    buildFeatures { buildConfig = true }

    signingConfigs {
        create("fija") {
            storeFile = file("gastos.jks")
            storePassword = "gastos123"
            keyAlias = "gastos"
            keyPassword = "gastos123"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("fija")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }

    lint {
        abortOnError = false
        checkReleaseBuilds = false
    }
}
