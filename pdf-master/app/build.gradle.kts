import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

// Signing data and production ad units are read from keystore.properties (never committed) or the environment.
val privateProps = Properties().apply {
    rootProject.file("keystore.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
}
fun secret(name: String): String? = privateProps.getProperty(name) ?: System.getenv(name)

// Google's public sample ad units. They never earn money and are safe to click.
val testAdApp = "ca-app-pub-3940256099942544~3347511713"
val testBanner = "ca-app-pub-3940256099942544/9214589741"
val testInterstitial = "ca-app-pub-3940256099942544/1033173712"

android {
    namespace = "com.pdfmaster.docs"
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }

    defaultConfig {
        applicationId = "com.pdfmaster.docs"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "1.0.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a", "x86_64") }
    }

    signingConfigs {
        val store = secret("PDFMASTER_STORE_FILE")
        if (store != null) create("release") {
            storeFile = rootProject.file(store)
            storePassword = secret("PDFMASTER_STORE_PASSWORD")
            keyAlias = secret("PDFMASTER_KEY_ALIAS")
            keyPassword = secret("PDFMASTER_KEY_PASSWORD")
        }
    }

    fun com.android.build.api.dsl.VariantDimension.ads(app: String, banner: String, interstitial: String) {
        manifestPlaceholders["admobAppId"] = app
        buildConfigField("String", "AD_BANNER", "\"$banner\"")
        buildConfigField("String", "AD_INTERSTITIAL", "\"$interstitial\"")
    }

    buildTypes {
        debug { ads(testAdApp, testBanner, testInterstitial) }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.findByName("release")
            // Without production IDs a release simply has no ads; test ads must never reach users.
            ads(
                secret("PDFMASTER_ADMOB_APP_ID") ?: testAdApp,
                secret("PDFMASTER_AD_BANNER").orEmpty(),
                secret("PDFMASTER_AD_INTERSTITIAL").orEmpty(),
            )
            ndk { debugSymbolLevel = "SYMBOL_TABLE" }
        }
    }

    // The same real documents that test the engine also test the app.
    sourceSets["androidTest"].assets.directories += "../core/engine/src/androidTest/assets"
    // The device tests also run on the development machine, as a quick check before the slow run on a device.
    sourceSets["test"].kotlin.directories += "src/androidTest/kotlin"

    buildFeatures {
        compose = true
        buildConfig = true
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    androidResources {
        noCompress += "traineddata"
        // Libraries bring texts in about 80 languages. The app is in English, so it must not claim the others.
        localeFilters += "en"
    }
    packaging {
        resources.excludes += setOf(
            "META-INF/versions/9/OSGI-INF/MANIFEST.MF", "META-INF/LICENSE*", "META-INF/NOTICE*", "META-INF/DEPENDENCIES",
            // Bouncy Castle ships tables for post-quantum schemes that PDF encryption does not use.
            "org/bouncycastle/pqc/**",
        )
    }
    // Draws the real screens in many sizes without a device. Pictures: app/build/screens.
    testOptions.unitTests {
        isIncludeAndroidResources = true
        all { t ->
            t.maxHeapSize = "3g"
            t.systemProperty("robolectric.graphicsMode", "NATIVE")
            t.systemProperty("robolectric.logging", "stdout")
            t.systemProperty("screens", layout.buildDirectory.dir("screens").get().asFile.path)
            t.systemProperty("documents", rootProject.file("core/engine/src/androidTest/assets").path)
            for (k in listOf("only", "set")) providers.gradleProperty(k).orNull?.let { v -> t.systemProperty(k, v) }
        }
    }
    bundle { language { enableSplit = false } }
    lint {
        abortOnError = true
        checkReleaseBuilds = true
        disable += setOf("GradleDependency", "NewerVersionAvailable", "AndroidGradlePluginVersion", "OldTargetApi")
    }
}

ksp { arg("room.schemaLocation", "$projectDir/schemas") }

dependencies {
    implementation(project(":core:domain"))
    implementation(project(":core:engine"))
    implementation(libs.androidx.core)
    implementation(libs.androidx.splash)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)
    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)
    implementation(libs.datastore)
    implementation(libs.work)
    implementation(libs.camera.core)
    implementation(libs.camera.camera2)
    implementation(libs.camera.lifecycle)
    implementation(libs.camera.view)
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.androidx.hilt.work)
    ksp(libs.androidx.hilt.compiler)
    implementation(libs.androidx.hilt.navigation)
    implementation(libs.coroutines.android)
    implementation(libs.reorderable)
    implementation(libs.ads)
    implementation(libs.ump)
    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.pdfium)
    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.compose.test)
    testImplementation(libs.espresso.intents)
    testImplementation(libs.androidx.test.runner)
    testImplementation(libs.androidx.junit)
    androidTestImplementation(platform(libs.compose.bom))
    androidTestImplementation(libs.compose.test)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.espresso.intents)
    debugImplementation(libs.compose.test.manifest)
}
