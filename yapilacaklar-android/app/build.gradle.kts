import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.gms.google-services")
}

android {
    namespace = "com.yapilacaklar.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.yapilacaklar.app"
        minSdk = 26
        targetSdk = 35
        versionCode = 13
        versionName = "9.0"
    }

    // İmza anahtarı depoda tutulmaz. Bilgiler şuradan okunur:
    //  - yerelde: yapilacaklar-android/keystore.properties (git dışında)
    //  - GitHub Actions'ta: SIGNING_* gizli değişkenleri
    // Hiçbiri yoksa geçici debug anahtarı kullanılır.
    val keystoreProps = Properties().apply {
        val f = rootProject.file("keystore.properties")
        if (f.exists()) f.inputStream().use { load(it) }
    }
    fun signingValue(prop: String, env: String): String? =
        keystoreProps.getProperty(prop) ?: System.getenv(env)?.takeIf { it.isNotBlank() }
    val storePath = signingValue("storeFile", "SIGNING_STORE_FILE")
    val hasSigning = storePath != null && file(storePath).exists()

    signingConfigs {
        if (hasSigning) {
            create("yerel") {
                storeFile = file(storePath!!)
                storePassword = signingValue("storePassword", "SIGNING_STORE_PASSWORD")
                keyAlias = signingValue("keyAlias", "SIGNING_KEY_ALIAS")
                keyPassword = signingValue("keyPassword", "SIGNING_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            signingConfig = signingConfigs.getByName(if (hasSigning) "yerel" else "debug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
    }
    testOptions {
        // Ekran görüntüsü testleri (Robolectric) uygulama kaynaklarını kullanır.
        unitTests.isIncludeAndroidResources = true
        unitTests.all { test ->
            if (project.hasProperty("screenshots")) test.systemProperty("screenshots", "1")
            else test.exclude("**/DesignScreenshotTest*")
            test.systemProperty("robolectric.dependency.repo.url", "https://maven-central.storage-download.googleapis.com/maven2")
        }
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.exifinterface:exifinterface:1.3.7")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.work:work-runtime-ktx:2.10.0")
    // Firebase eski bir fragment sürümü getirir; izin istekleri için güncel sürüm gerekir.
    implementation("androidx.fragment:fragment-ktx:1.8.5")
    implementation(platform("com.google.firebase:firebase-bom:33.7.0"))
    implementation("com.google.firebase:firebase-firestore")
    implementation("com.google.firebase:firebase-auth")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.9.0")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
    implementation("androidx.compose.ui:ui-tooling-preview")
    debugImplementation("androidx.compose.ui:ui-tooling")
    testImplementation("junit:junit:4.13.2")
    // Yalnızca testlerde: tasarımın ekran görüntüsünü bilgisayarda almak için.
    testImplementation("org.robolectric:robolectric:4.14.1")
    testImplementation(composeBom)
    testImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
