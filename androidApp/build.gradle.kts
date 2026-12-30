import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.jetbrains.compose)
}

android {
    namespace = "com.softify.android"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.softify.kmp"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "5.1.0-kmp"
        ndk {
            abiFilters += listOf("arm64-v8a")
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }

    buildFeatures {
        compose = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    sourceSets {
        getByName("main") {
            kotlin.srcDirs(
                "src/main/kotlin",
                "../desktopApp/src/main/kotlin",
            )
            jniLibs.srcDirs("src/main/jniLibs")
        }
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

// Exclude desktop-only files when compiling the Android target (keep androidApp's own DB files)
tasks.withType<KotlinCompile>().configureEach {
    exclude { el ->
        val p = el.file.absolutePath.replace('\\', '/')
        p.contains("/desktopApp/") && (
            p.endsWith("/Main.kt") ||
                p.endsWith("/SoftifyDatabase.kt") ||
                p.endsWith("/PlaylistDao.kt") ||
                p.contains("/desktop/") ||
                p.contains("/feature/shell/")
            )
    }
}

dependencies {
    implementation(compose.material3)
    implementation(compose.materialIconsExtended)
    implementation(compose.foundation)
    implementation(compose.animation)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.media3.session)
    implementation(libs.androidx.media3.common)
    implementation(libs.coroutines.core)
    implementation(libs.coroutines.android)
    implementation(libs.serialization.json)
    implementation(libs.ktor.client.core)
    implementation(libs.ktor.client.cio)
    implementation(libs.ktor.client.content.negotiation)
    implementation(libs.ktor.serialization.json)
    implementation(libs.coil.compose)
    implementation(libs.coil.network.ktor3)
    implementation("net.java.dev.jna:jna:5.15.0@aar")
}
