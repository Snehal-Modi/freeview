import java.util.Properties

// Kotlin itself comes built in with the Android Gradle Plugin 9.
plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

// The keys are read from local.properties, which is git-ignored.
// If they are missing the app still builds and asks for them on first open.
val localProperties = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}
fun key(name: String) = "\"${localProperties.getProperty(name).orEmpty().trim()}\""

// Only for testing against a fake server: gradlew assembleDebug -PtmdbBaseUrl=http://10.0.2.2:8099/3/
val testBaseUrl = providers.gradleProperty("tmdbBaseUrl").getOrElse("")

// GitHub Actions passes its run number, so each release is newer than the last one.
val buildNumber = providers.gradleProperty("buildNumber").getOrElse("1").toInt()

// Android only updates an app when the new APK is signed with the same key as the old one.
// Without this git-ignored file, the normal debug key of the PC is used.
val keystore = rootProject.file("freeview.keystore")

android {
    namespace = "io.github.snehalmodi.freeview"
    compileSdk = 37

    defaultConfig {
        applicationId = "io.github.snehalmodi.freeview"
        minSdk = 26
        targetSdk = 36
        versionCode = buildNumber
        versionName = "1.0.$buildNumber"
        buildConfigField("String", "TMDB_KEY", key("tmdb.key"))
        buildConfigField("String", "OMDB_KEY", key("omdb.key"))
        buildConfigField("String", "TMDB_BASE_URL", "\"$testBaseUrl\"")
    }

    signingConfigs {
        if (keystore.exists()) getByName("debug") { storeFile = keystore }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)
    implementation(libs.activity.compose)
    implementation(libs.navigation.compose)
    implementation(libs.lifecycle.viewmodel)
    implementation(libs.media3.exoplayer)
    implementation(libs.media3.ui)
    implementation(libs.coil.compose)
    implementation(libs.coil.okhttp)
    implementation(libs.okhttp)
    implementation(libs.serialization.json)
    implementation(libs.coroutines.android)

    testImplementation(libs.junit)
    testImplementation(libs.okhttp.mockwebserver)
}
