plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("com.google.devtools.ksp")
}

android {
    namespace = "com.antifurto.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.antifurto.app"
        minSdk = 26          // Android 8.0 — mínimo viável p/ Foreground Service + canais de notificação
        // CORREÇÃO (auditoria): elevado para 35 — a restrição do Android 15 é só sobre
        // iniciar FGS de câmera/microfone/mídia A PARTIR de um BroadcastReceiver de
        // BOOT_COMPLETED. Nosso BootReceiver.kt não faz isso (ver o próprio arquivo),
        // então não há impedimento em usar o target mais atual exigido pela Play Store.
        targetSdk = 35
        versionCode = 2
        versionName = "0.2.0-corrigido"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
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
        viewBinding = true
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("com.google.android.material:material:1.12.0")
    implementation("androidx.constraintlayout:constraintlayout:2.1.4")
    implementation("androidx.lifecycle:lifecycle-service:2.8.4")
    implementation("androidx.work:work-runtime-ktx:2.9.1")

    // Localização
    implementation("com.google.android.gms:play-services-location:21.3.0")

    // Persistência local (histórico de eventos, fila de reenvio)
    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    ksp("androidx.room:room-compiler:2.6.1")

    // Segurança (armazenamento criptografado de palavra-chave / PIN / telefone do dono)
    implementation("androidx.security:security-crypto:1.1.0-alpha06")

    // CameraX — ETAPA 6, gravação real (corrigido: antes não havia dependência de câmera)
    val cameraxVersion = "1.3.4"
    implementation("androidx.camera:camera-core:$cameraxVersion")
    implementation("androidx.camera:camera-camera2:$cameraxVersion")
    implementation("androidx.camera:camera-lifecycle:$cameraxVersion")
    implementation("androidx.camera:camera-video:$cameraxVersion")

    // Comunicação real com o backend próprio (corrigido: antes o envio era um stub)
    implementation("com.squareup.okhttp3:okhttp:4.12.0")

    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
}
