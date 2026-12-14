import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
}

android {
    namespace = "io.github.zivpeltz.guitaringo"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        applicationId = "io.github.zivpeltz.guitaringo"
        minSdk = 26
        targetSdk = 36
        // CI passes -PbuildNumber=N for test builds: version "0.1.0-build.N", code 1000+N.
        val base = providers.gradleProperty("guitaringoVersion").get()
        val build = providers.gradleProperty("buildNumber").orNull?.toIntOrNull()
        versionCode = if (build != null) 1000 + build else 1
        versionName = if (build != null) "$base-build.$build" else base
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    // Test builds are signed with a key kept only in CI secrets and this machine's local.properties,
    // so each build installs over the last one. Without it, Android's usual debug key is used.
    val localProps = Properties().apply {
        rootProject.file("local.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
    }
    val testKeystore = System.getenv("GUITARINGO_KEYSTORE") ?: localProps.getProperty("guitaringo.keystore")
    val testPassword = System.getenv("GUITARINGO_KEYSTORE_PASSWORD") ?: localProps.getProperty("guitaringo.keystorePassword")
    signingConfigs {
        if (testKeystore != null && testPassword != null) {
            create("test") {
                storeFile = file(testKeystore)
                storePassword = testPassword
                keyAlias = "guitaringo-test"
                keyPassword = testPassword
            }
        }
    }

    buildTypes {
        debug {
            signingConfigs.findByName("test")?.let { signingConfig = it }
        }
        release {
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons)
    debugImplementation(libs.compose.ui.tooling)

    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)
    implementation(libs.datastore.preferences)
    implementation(libs.kotlinx.serialization.json)

    testImplementation(libs.junit)
}
