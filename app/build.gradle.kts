plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.yyed.laochat"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.yyed.laochat"
        minSdk = 26
        targetSdk = 34
        versionCode = 1
        versionName = "1.0"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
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

// 不使用任何第三方依赖：只用平台 API + org.json，
// 这样在云端编译时不会因为依赖解析失败而挂掉。
