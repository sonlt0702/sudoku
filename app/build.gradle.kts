import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

// Thông tin ký nằm trong keystore.properties ở thư mục gốc (đã gitignore, không commit)
val keystoreProps = Properties()
val keystoreFile: File = rootProject.file("keystore.properties")
if (keystoreFile.exists()) keystoreFile.inputStream().use { keystoreProps.load(it) }

android {
    namespace = "com.lts.puzzlegaming.sudoku"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.lts.puzzlegaming.sudoku"
        minSdk = 24
        targetSdk = 36
        versionCode = 13
        versionName = "1.0.4"
    }

    signingConfigs {
        if (keystoreProps.getProperty("storeFile") != null) {
            create("release") {
                storeFile = file(keystoreProps.getProperty("storeFile"))
                storePassword = keystoreProps.getProperty("storePassword")
                keyAlias = keystoreProps.getProperty("keyAlias")
                keyPassword = keystoreProps.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.findByName("release")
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
    implementation(platform(libs.androidx.compose.bom))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.activity.compose)

    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.play.services.ads)

    // Quét đề từ ảnh: camera + nhận diện chữ số ngay trên máy (bản đóng gói sẵn, không cần mạng)
    implementation(libs.bundles.camerax)
    implementation(libs.mlkit.text.recognition)
    implementation(libs.androidx.exifinterface) // Xoay ảnh thư viện đúng chiều

    // Bảng xếp hạng thế giới: đăng nhập ẩn danh + Firestore (gói miễn phí Spark, không cần server)
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.auth)
    implementation(libs.firebase.firestore)
    implementation(libs.play.app.update.ktx) // Báo có bản mới trên Play ngay trong app

    testImplementation(libs.junit)
}
