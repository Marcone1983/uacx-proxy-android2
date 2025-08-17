plugins {
  id("com.android.application")
  id("org.jetbrains.kotlin.android")
}

android {
  namespace = "net.growverse.uacxproxy"
  compileSdk = 34

  defaultConfig {
    applicationId = "net.growverse.uacxproxy"
    minSdk = 26
    targetSdk = 34
    versionCode = 1
    versionName = "1.0.0"
  }

  buildTypes {
    release {
      isMinifyEnabled = true
      proguardFiles(
        getDefaultProguardFile("proguard-android-optimize.txt"),
        "proguard-rules.pro"
      )
    }
    debug { isMinifyEnabled = false }
  }

  packaging {
    resources.excludes += setOf("META-INF/DEPENDENCIES", "META-INF/INDEX.LIST")
  }

  buildFeatures { viewBinding = true }
}

dependencies {
  implementation("org.jetbrains.kotlin:kotlin-stdlib:1.9.24")
  implementation("com.squareup.okhttp3:okhttp:4.12.0")
  implementation("androidx.core:core-ktx:1.13.1")
  implementation("androidx.appcompat:appcompat:1.7.0")
  implementation("com.google.android.material:material:1.12.0")
  implementation("androidx.work:work-runtime-ktx:2.9.1")
}
