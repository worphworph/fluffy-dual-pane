plugins { id("com.android.library") version "9.3.0" }
android {
    namespace = "app.fluffy.librera.engine"
    compileSdk = 37
    defaultConfig { minSdk = 24 }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_21; targetCompatibility = JavaVersion.VERSION_21 }
    val binaries = providers.gradleProperty("libreraNativeDir").orNull
    if (binaries != null) sourceSets.getByName("main").jniLibs.srcDir(binaries)
    consumerProguardFiles("consumer-rules.pro")
}
dependencies { implementation("net.lingala.zip4j:zip4j:2.11.6") }
