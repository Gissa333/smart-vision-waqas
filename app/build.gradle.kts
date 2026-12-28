// © 2026 وقاص عباس جاويش — جميع الحقوق محفوظة.
import java.io.File
plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
android {
    namespace = "com.waqas.smartvision"
    compileSdk = 34
    defaultConfig {
        applicationId = "com.waqas.smartvision"
        minSdk = 24
        targetSdk = 34
        versionCode = 4
        versionName = "1.0.3"
    }
    signingConfigs { create("stable") {
        val p = System.getenv("RELEASE_STORE_FILE")
        if (!p.isNullOrBlank()) {
            storeFile = File(p); storePassword = System.getenv("RELEASE_STORE_PASSWORD")
            keyAlias = System.getenv("RELEASE_KEY_ALIAS")
            keyPassword = System.getenv("RELEASE_KEY_PASSWORD"); storeType = "PKCS12"
        } } }
    buildTypes { release {
        if (!System.getenv("RELEASE_STORE_FILE").isNullOrBlank())
            signingConfig = signingConfigs.getByName("stable")
        isMinifyEnabled = false } }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
    // نماذج ML Kit تُفتح بـ AssetManager.openFd وتشترط عدم ضغطها داخل APK
    androidResources { noCompress += listOf("tflite", "pb", "binarypb", "data", "bin") }
}
dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("androidx.activity:activity-ktx:1.9.2")
    val camerax = "1.3.4"
    implementation("androidx.camera:camera-core:$camerax")
    implementation("androidx.camera:camera-camera2:$camerax")
    implementation("androidx.camera:camera-lifecycle:$camerax")
    implementation("androidx.camera:camera-view:$camerax")
    // ML Kit على الجهاز بنماذج مضمّنة: كشف أشياء + تصنيف صور + وضعية جسم
    implementation("com.google.mlkit:object-detection:17.0.2")
    implementation("com.google.mlkit:image-labeling:17.0.9")
    implementation("com.google.mlkit:pose-detection:18.0.0-beta5")
    testImplementation("junit:junit:4.13.2")
}
