import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

/** Baca pengaturan lokal (tidak ikut dibagikan) dari local.properties di root project. */
fun localProperty(key: String): String? {
    val file = rootProject.file("local.properties")
    if (!file.exists()) return null
    val props = Properties()
    file.inputStream().use { props.load(it) }
    return props.getProperty(key)?.trim()?.takeIf { it.isNotEmpty() }
}

// Firebase (push notification FCM) hanya aktif bila app/google-services.json sudah ditaruh.
// Tanpa file itu build tetap jalan; notifikasi lokal (mis. "impor selesai") tetap bekerja.
val hasGoogleServicesJson = file("google-services.json").exists()
if (hasGoogleServicesJson) {
    apply(plugin = libs.plugins.google.services.get().pluginId)
}

android {
    namespace = "com.example.sabu"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.example.sabu"
        minSdk = 24
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // Alamat API SABU (Laravel, `php artisan serve` di localhost:8000).
        // Default 10.0.2.2 = localhost komputer dilihat dari emulator Android.
        // Bisa diganti tanpa mengubah file ini lewat local.properties, mis.:
        //   sabu.apiBaseUrl=http://127.0.0.1:8000/api/v1/   (HP fisik + `adb reverse tcp:8000 tcp:8000`)
        val apiBaseUrl = localProperty("sabu.apiBaseUrl") ?: "http://10.0.2.2:8000/api/v1/"
        buildConfigField("String", "API_BASE_URL", "\"$apiBaseUrl\"")
        // Masuk & Daftar: false = API sungguhan. Isi `sabu.useDummyAuth=true` di local.properties untuk dummy.
        buildConfigField("boolean", "USE_DUMMY_AUTH", localProperty("sabu.useDummyAuth") ?: "false")
        // Pustaka & Impor: false = API sungguhan (/ebooks). `sabu.useDummyLibrary=true` untuk dummy.
        buildConfigField("boolean", "USE_DUMMY_LIBRARY", localProperty("sabu.useDummyLibrary") ?: "false")
        // Jelajah: masih dummy karena API SABU v1 belum punya pencarian ebook eksternal.
        buildConfigField("boolean", "USE_DUMMY_EXPLORE", "true")
        // True bila app/google-services.json ada (Firebase Cloud Messaging bisa dipakai).
        buildConfigField("boolean", "FCM_ENABLED", hasGoogleServicesJson.toString())
    }

    buildTypes {
        release {
            optimization {
                enable = true
                packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**")
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)

    // Koneksi API
    implementation(libs.retrofit)
    implementation(libs.retrofit.converter.kotlinx.serialization)
    implementation(libs.okhttp.logging.interceptor)
    implementation(libs.kotlinx.serialization.json)

    // Push notification (Firebase Cloud Messaging)
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.messaging)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
