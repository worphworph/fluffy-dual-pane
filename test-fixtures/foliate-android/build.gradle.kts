plugins {
    id("com.android.application") version "9.3.0"
    id("org.jetbrains.kotlin.plugin.compose") version "2.4.10"
}
android {
    namespace = "test.foliate.smoke"
    compileSdk = 37
    defaultConfig { applicationId = "test.foliate.smoke"; minSdk = 30; targetSdk = 37; versionCode = 1; versionName = "1.0" }
    buildFeatures { compose = true }
}
kotlin {
    jvmToolchain(21)
    compilerOptions { optIn.set(listOf("androidx.compose.foundation.ExperimentalFoundationApi", "androidx.compose.material3.ExperimentalMaterial3Api", "androidx.compose.material3.ExperimentalMaterial3ExpressiveApi")) }
}
dependencies {
    implementation(platform("androidx.compose:compose-bom-alpha:2026.07.00"))
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.compose.material3:material3-android:1.5.0-alpha24")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.runtime:runtime:1.11.4")
}
