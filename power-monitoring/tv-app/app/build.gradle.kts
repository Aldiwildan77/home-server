plugins { id("com.android.application") }

android {
    namespace = "dev.homeserver.tvpower"
    compileSdk = 37
    defaultConfig {
        applicationId = "dev.homeserver.tvpower"
        minSdk = 29
        targetSdk = 34
        versionCode = 1
        versionName = "1.0.0"
    }
    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            signingConfig = signingConfigs.getByName("debug")
        }
    }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
}
