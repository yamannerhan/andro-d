plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

val ciVersionCode = (project.findProperty("versionCode") as String?)?.toIntOrNull() ?: 1
val keystorePath: String? = System.getenv("SARI_KEYSTORE_PATH")

android {
    namespace = "com.erhanyaman.erhanadmin"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.erhanyaman.erhanadmin"
        minSdk = 26
        targetSdk = 35
        versionCode = ciVersionCode
        versionName = "1.0.$ciVersionCode"
        // Kullanici uygulamasindaki ile ayni acik anahtar: ozel anahtar dogrulamasi icin
        buildConfigField("String", "PUBLIC_KEY_HEX", "\"c099eedace20dbbec201cce9b388b90fdc764f9c2719f920fb3de0a91a8fe4cb\"")
        buildConfigField("String", "DEFAULT_REPO", "\"yamannerhan/erhann\"")
        buildConfigField("String", "MOBILE_PUBLIC_KEY_HEX", "\"ffd06f1673ddacf3d4e3df89ef2d479d5cc7d3cecac359b40de3567de271bb88\"")
    }
    signingConfigs {
        if (keystorePath != null && file(keystorePath).exists()) {
            create("release") {
                storeFile = file(keystorePath)
                storePassword = System.getenv("SARI_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("SARI_KEY_ALIAS")
                keyPassword = System.getenv("SARI_KEY_PASSWORD")
            }
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.findByName("release")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true; buildConfig = true }
    packaging { resources.excludes += setOf("/META-INF/{AL2.0,LGPL2.1}", "META-INF/versions/9/OSGI-INF/MANIFEST.MF") }
    testOptions { unitTests.isReturnDefaultValues = true }
    lint { textReport = true; abortOnError = true }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("org.bouncycastle:bcprov-jdk18on:1.79")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
}
