plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.meuapp.printstudio"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.meuapp.printstudio"
        minSdk = 24
        targetSdk = 34
        versionCode = (System.getenv("GITHUB_RUN_NUMBER") ?: "1").toInt()
        versionName = "0.1.$versionCode"
    }

    signingConfigs {
        create("release") {
            val arquivoSecreto = System.getenv("CHAVE_ARQUIVO")
            val senhaSecreta = System.getenv("CHAVE_SENHA")
            if (!arquivoSecreto.isNullOrEmpty() && !senhaSecreta.isNullOrEmpty()) {
                storeFile = file(arquivoSecreto)
                storePassword = senhaSecreta
                keyAlias = System.getenv("CHAVE_APELIDO") ?: "printstudio"
                keyPassword = System.getenv("CHAVE_SENHA_CHAVE") ?: senhaSecreta
            } else {
                storeFile = file("print-studio.jks")
                storePassword = "printstudio"
                keyAlias = "printstudio"
                keyPassword = "printstudio"
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("com.google.android.material:material:1.12.0")
    implementation("androidx.print:print:1.0.0")
}
