import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.potpals.app"
    compileSdk = 36
    defaultConfig {
        applicationId = "com.potpals.app"
        minSdk = 26
        targetSdk = 36
        versionCode = 2
        versionName = "0.2"
    }
    // The key lives in signing/, which is never committed. Without it, release builds are left unsigned.
    val keyInfo = rootProject.file("signing/signing.properties")
    if (keyInfo.exists()) {
        val secret = Properties().apply { keyInfo.inputStream().use { load(it) } }.getProperty("password")
        signingConfigs.create("share") {
            storeFile = rootProject.file("signing/potpals.jks")
            storePassword = secret
            keyAlias = "potpals"
            keyPassword = secret
        }
        buildTypes.getByName("release").signingConfig = signingConfigs.getByName("share")
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures { compose = true }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2025.12.00"))
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.12.4")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.10.0")
    implementation("androidx.core:core-ktx:1.17.0")
    testImplementation("junit:junit:4.13.2")
}
