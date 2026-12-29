plugins { id("com.android.library") version "9.3.0" }
android {
    namespace = "app.fluffy.librera.engine"
    compileSdk = 37
    defaultConfig { minSdk = 24; consumerProguardFiles("consumer-rules.pro") }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_21; targetCompatibility = JavaVersion.VERSION_21 }
    val binaries = providers.gradleProperty("libreraNativeDir").orNull
    if (binaries != null) sourceSets.getByName("main").jniLibs.srcDir(binaries)
}
dependencies { implementation("net.lingala.zip4j:zip4j:2.11.6") }

val validateLibreraNative = tasks.register("validateLibreraNative") {
    doLast {
        val path = providers.gradleProperty("libreraNativeDir").orNull
            ?: error("A verified native Librera source build must be supplied with -PlibreraNativeDir")
        val dir = file(path)
        val required = listOf("libmupdf.so","libarchive.so","libmobi.so","libdjvu.so","libtiff.so")
        val abis = dir.listFiles()?.filter { it.isDirectory } ?: emptyList()
        check(abis.isNotEmpty() && abis.all { abi -> required.all { File(abi,it).isFile } }) {
            "Missing verified Librera codecs in native ABI output"
        }
    }
}
tasks.configureEach {
    if (name.startsWith("merge") && (name.endsWith("JniLibFolders") || name.endsWith("NativeLibs"))) dependsOn(validateLibreraNative)
}
