plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.tuandv.xsmb"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.tuandv.xsmb"
        minSdk = 26 // Android 8+: adaptive icon, không cần ảnh PNG dự phòng
        targetSdk = 34
        versionCode = 3 // 1 = bản Capacitor cũ (cùng gói, cùng key): cài đè được
        versionName = "1.0.1"
    }

    buildTypes {
        // Cài tay từ trang tải (không qua Play) — ký bằng debug key của chiếc Mac build,
        // giống Tra Số VN và bản XSMB cũ. Bản sau phải build trên cùng máy thì mới cài đè được.
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("debug")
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
