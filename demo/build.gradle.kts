plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

/**
 * App de demonstração (Seção 11, etapa 7 do assistente) — separado do app principal
 * de propósito: é um ambiente seguro para o usuário testar o mapeamento de teclado/mouse
 * sem precisar abrir o Free Fire de verdade. Não depende do Mobilador FF para compilar
 * nem contém qualquer lógica de mapeamento — apenas uma área de alvos que responde a
 * toques, para o usuário sentir o resultado do serviço de acessibilidade em ação.
 */
android {
    namespace = "com.mobilador.ff.demo"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.mobilador.ff.demo"
        minSdk = 28
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0-alpha"
    }

    buildTypes {
        debug {
            isMinifyEnabled = false
            applicationIdSuffix = ".debug"
        }
        release {
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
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
    implementation(platform("androidx.compose:compose-bom:2024.11.00"))
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    debugImplementation("androidx.compose.ui:ui-tooling")
}
