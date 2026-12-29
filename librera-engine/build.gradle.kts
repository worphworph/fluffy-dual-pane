import java.security.MessageDigest

plugins { id("com.android.library") }
android {
    namespace = "app.fluffy.librera.engine"
    compileSdk = 37
    defaultConfig { minSdk = 24; consumerProguardFiles("consumer-rules.pro") }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_21; targetCompatibility = JavaVersion.VERSION_21 }
}
dependencies { implementation("net.lingala.zip4j:zip4j:2.11.6") }

fun checkNativeDigest(a: File,b: File): Boolean {
    fun digest(f: File): ByteArray {
        val md=MessageDigest.getInstance("SHA-256")
        f.inputStream().use { stream -> val buf=ByteArray(65536); while(true) { val n=stream.read(buf); if(n<0) break; md.update(buf,0,n) } }
        return md.digest()
    }
    return MessageDigest.isEqual(digest(a),digest(b))
}

val validateLibreraNative = tasks.register("validateLibreraNative") {
    doLast {
        val path = providers.gradleProperty("libreraNativeDir").orNull
            ?: error("A verified native Librera source build must be supplied with -PlibreraNativeDir")
        val dir = file(path)
        val required = listOf("libmupdf.so","libarchive.so","libmobi.so","libdjvu.so","libtiff.so")
        val abis = dir.listFiles()?.filter { it.isDirectory } ?: emptyList()
        val staged=file("src/main/jniLibs")
        check(abis.isNotEmpty() && abis.all { abi -> required.all { name ->
            val input=File(abi,name); val output=File(File(staged,abi.name),name)
            input.isFile && output.isFile && input.length()==output.length() &&
                checkNativeDigest(input,output)
        } }) {
            "Missing verified Librera codecs in native ABI output"
        }
    }
}
tasks.configureEach {
    if (name.startsWith("merge") && (name.endsWith("JniLibFolders") || name.endsWith("NativeLibs"))) dependsOn(validateLibreraNative)
}
