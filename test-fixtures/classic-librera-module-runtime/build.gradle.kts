plugins { id("com.android.application") version "9.3.0" }
android { namespace="test.librera.module"; compileSdk=37
defaultConfig { applicationId="test.librera.module"; minSdk=30;targetSdk=35;versionCode=1;versionName="1.0" }
compileOptions { sourceCompatibility=JavaVersion.VERSION_21;targetCompatibility=JavaVersion.VERSION_21 } }
dependencies {implementation(project(":engine"))}