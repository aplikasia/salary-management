plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
// agconnect-services.json dimuat turun dari AppGallery Connect (diperlukan untuk IAP).
// Jika fail belum ada, APK masih boleh dibina untuk ujian.
if (file("agconnect-services.json").exists()) {
    apply(plugin = "com.huawei.agconnect")
}

android {
    namespace = "com.aplikasia.salarymanagement"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.aplikasia.salarymanagement"
        minSdk = 24
        targetSdk = 34
        versionCode = 13
        versionName = "1.3.1"
        // ID iklan: ganti dengan ID sebenar dari Petal Ads selepas app diluluskan.
        buildConfigField("String", "BANNER_ID", "\"" + (System.getenv("SM_BANNER_ID") ?: "testw6vs28auh3") + "\"")
        buildConfigField("String", "INTERSTITIAL_ID", "\"" + (System.getenv("SM_INTERSTITIAL_ID") ?: "testb4znbuh3n2") + "\"")
        buildConfigField("String", "IAP_PUBLIC_KEY", "\"" + (System.getenv("SM_IAP_PUBLIC_KEY") ?: "").replace("\n", "").replace(" ", "") + "\"")
    }

    signingConfigs {
        create("release") {
            val ks = System.getenv("SM_KEYSTORE_FILE")
            if (ks != null && file(ks).exists()) {
                storeFile = file(ks)
                storePassword = System.getenv("SM_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("SM_KEY_ALIAS")
                keyPassword = System.getenv("SM_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            val ks = System.getenv("SM_KEYSTORE_FILE")
            if (ks != null && file(ks).exists()) signingConfig = signingConfigs.getByName("release")
        }
    }
    buildFeatures { buildConfig = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

dependencies {
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("androidx.webkit:webkit:1.11.0")
    implementation("androidx.activity:activity-ktx:1.9.1")
    implementation("com.huawei.hms:ads-lite:13.4.54.300")
    implementation("com.huawei.hms:iap:6.10.0.300")
}
