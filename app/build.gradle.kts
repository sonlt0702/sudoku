plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.lts.puzzlegaming.sudoku"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.lts.puzzlegaming.sudoku"
        minSdk = 24
        targetSdk = 36
        versionCode = 8
        versionName = "1.0.0"
    }

    buildTypes {
        release {
            // Bật R8 để thu gọn & tối ưu APK (rule riêng đặt trong src/main/keepRules)
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.10.01")
    implementation(composeBom)

    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.activity:activity-compose:1.9.3")

    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("com.google.android.gms:play-services-ads:25.5.0")

    // Quét đề từ ảnh: camera + nhận diện chữ số ngay trên máy (bản đóng gói sẵn, không cần mạng)
    // ≥ 1.4.0: thư viện native căn lề 16 KB (Google Play bắt buộc với Android 15+)
    val cameraX = "1.4.2"
    implementation("androidx.camera:camera-core:$cameraX")
    implementation("androidx.camera:camera-camera2:$cameraX")
    implementation("androidx.camera:camera-lifecycle:$cameraX")
    implementation("androidx.camera:camera-view:$cameraX")
    implementation("com.google.mlkit:text-recognition:16.0.1")
    implementation("androidx.exifinterface:exifinterface:1.3.7") // Xoay ảnh thư viện đúng chiều

    testImplementation("junit:junit:4.13.2")
}
