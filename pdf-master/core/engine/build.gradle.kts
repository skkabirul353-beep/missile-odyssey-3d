plugins {
    alias(libs.plugins.android.library)
}
android {
    namespace = "com.pdfmaster.core.engine"
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }
    defaultConfig {
        minSdk = 26
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        consumerProguardFiles("consumer-rules.pro")
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    androidResources { noCompress += "traineddata" }
    packaging { resources.excludes += setOf("META-INF/versions/9/OSGI-INF/MANIFEST.MF", "META-INF/LICENSE*", "META-INF/NOTICE*") }
}
dependencies {
    api(project(":core:domain"))
    implementation(project(":core:ocr-tesseract"))
    implementation(libs.pdfbox)
    constraints {
        // PDFBox asks for a release from 2022. This is the same library with its later security corrections.
        listOf(libs.bouncycastle.prov, libs.bouncycastle.pkix, libs.bouncycastle.util).forEach { implementation(it) }
    }
    implementation(libs.pdfium)
    implementation(libs.androidx.exif)
    implementation(libs.coroutines.android)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.test.runner)
}
