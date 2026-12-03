plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.meuapp.printstudio"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.meuapp.printstudio"
        minSdk = 24
        targetSdk = 35
        versionCode = (System.getenv("GITHUB_RUN_NUMBER") ?: "1").toInt()
        versionName = "0.1.$versionCode"
    }

    signingConfigs {
        create("release") {
            val arquivo = System.getenv("CHAVE_ARQUIVO")
            val senha = System.getenv("CHAVE_SENHA")
            if (arquivo.isNullOrEmpty() || senha.isNullOrEmpty()) {
                throw GradleException("Faltam os Secrets da chave: CHAVE_BASE64 e CHAVE_SENHA.")
            }
            storeFile = file(arquivo)
            storePassword = senha
            keyAlias = System.getenv("CHAVE_APELIDO") ?: "printstudio"
            keyPassword = senha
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
