import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
}

// API key TMDB dibaca dari local.properties (file ini tidak ikut ke Git).
// Dapatkan key gratis di https://www.themoviedb.org/settings/api lalu isi: TMDB_API_KEY=xxxx
val tmdbApiKey: String = Properties().let { props ->
    val f = rootProject.file("local.properties")
    if (f.exists()) f.inputStream().use { props.load(it) }
    props.getProperty("TMDB_API_KEY", "").trim()
}

android {
    namespace = "com.example.movietracker"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.example.movietracker"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        buildConfigField("String", "TMDB_API_KEY", "\"$tmdbApiKey\"")
    }

    buildFeatures {
        buildConfig = true
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {

    implementation(libs.appcompat)
    implementation(libs.material)
    implementation(libs.activity)
    implementation(libs.constraintlayout)

    // Memuat poster film dari URL (TMDB)
    implementation(libs.glide)

    // Carousel film tren
    implementation(libs.recyclerview)

    // Iklan banner AdMob untuk pengguna Gratis
    implementation(libs.ads)

    testImplementation(libs.junit)
    androidTestImplementation(libs.ext.junit)
    androidTestImplementation(libs.espresso.core)
}