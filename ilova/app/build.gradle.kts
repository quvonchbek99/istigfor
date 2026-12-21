// Istig‘for ilovasi: nomi, versiyasi, imzo va kutubxonalar
plugins {
    id("com.android.application")
}

android {
    namespace = "uz.kuvonch.istigfor"
    compileSdk = 37

    defaultConfig {
        applicationId = "uz.kuvonch.istigfor"
        minSdk = 24            // Android 7.0 va undan yangi (Google bilan kirish kutubxonasi talabi)
        targetSdk = 36         // Google Play talabi (2026)
        versionCode = 4
        versionName = "1.3"
    }

    // Imzo kaliti repoda saqlanmaydi: yo‘li va paroli muhit o‘zgaruvchilaridan olinadi
    // (KALIT_FAYL, KALIT_PAROL, ixtiyoriy KALIT_NOMI). Ular bo‘lmasa, imzosiz yig‘iladi.
    val kalitFayli = System.getenv("KALIT_FAYL")
    signingConfigs {
        create("imzo") {
            if (kalitFayli != null) {
                storeFile = file(kalitFayli)
                storePassword = System.getenv("KALIT_PAROL")
                keyAlias = System.getenv("KALIT_NOMI") ?: "istigfor"
                keyPassword = System.getenv("KALIT_PAROL")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true          // keraksiz kod olib tashlanadi, ilova kichrayadi
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (kalitFayli != null) signingConfig = signingConfigs.getByName("imzo")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation("androidx.activity:activity:1.13.1")       // oyna, «orqaga» tugmasi, ekran chetlari
    implementation("androidx.core:core:1.20.0")               // bildirishnoma, ruxsatlar
    implementation("androidx.webkit:webkit:1.18.0")           // saytni ilova ichida xavfsiz ochish
    implementation("com.android.billingclient:billing:9.2.1") // Google Play to‘lovi (Pro)
    implementation("androidx.credentials:credentials:1.6.0")  // Google bilan kirish
    implementation("androidx.credentials:credentials-play-services-auth:1.6.0")
    implementation("com.google.android.libraries.identity.googleid:googleid:1.2.1")
}
