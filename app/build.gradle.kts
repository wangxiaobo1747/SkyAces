plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "com.xiaobo.skyaces"
    compileSdk {
        version = release(36) { minorApiLevel = 1 }
    }
    defaultConfig {
        applicationId = "com.xiaobo.skyaces"
        minSdk = 24
        targetSdk = 36
        versionCode = 2
        versionName = "2.0"
    }
    buildTypes {
        create("demo") {
            // A locally installable, non-debuggable demo build.
            isDebuggable = false
            signingConfig = signingConfigs.getByName("debug")
            optimization { enable = false }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {
    testImplementation(libs.junit)
}
