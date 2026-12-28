package app.fluffy.drive

import android.content.Context
import android.net.Uri
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.RequestBody.Companion.asRequestBody
import java.io.File
import org.json.JSONObject
import java.io.IOException
import java.io.OutputStream
import java.security.KeyStore
import java.util.concurrent.TimeUnit
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

object PrivateDrive {
    const val ORIGIN = "https://fluffy-private-auth.mariusz-pucek.workers.dev"
    private const val SCOPE = "https://www.googleapis.com/auth/drive"
    private const val API = "https://www.googleapis.com/drive/v3/files"
    const val FOLDER = "application/vnd.google-apps.folder"
    private const val KEY = "fluffy-private-drive-token"
    private val http = OkHttpClient.Builder().connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS).writeTimeout(60, TimeUnit.SECONDS)
        .followRedirects(false).followSslRedirects(false).build()
    private val jsonType = "application/json; charset=utf-8".toMediaType()
    private var access: String? = null
    private var expiry = 0L
    private fun prefs(c: Context) = c.getSharedPreferences("private_drive_private", Context.MODE_PRIVATE)
    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(KEY, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").apply {
            init(KeyGenParameterSpec.Builder(KEY, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())
        }.generateKey()
    }
    private fun saveRefresh(c: Context, token: String) {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val value = Base64.encodeToString(cipher.iv + cipher.doFinal(token.toByteArray(Charsets.UTF_8)), Base64.NO_WRAP)
        check(prefs(c).edit().putString("refresh",value).commit())
    }
    private fun refreshToken(c: Context): String {
        val stored = prefs(c).getString("refresh", null) ?: throw IOException("Not connected")
        val b = Base64.decode(stored, Base64.NO_WRAP)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE,key(),GCMParameterSpec(128,b.copyOfRange(0,12)))
        return cipher.doFinal(b.copyOfRange(12,b.size)).toString(Charsets.UTF_8)
    }
    fun connected(c: Context) = prefs(c).contains("refresh")
    // DocumentsProvider can be called in-process from the UI, not only through Binder.
    internal fun <T> onIo(block: () -> T): T =
        if (android.os.Looper.myLooper() == android.os.Looper.getMainLooper())
            kotlinx.coroutines.runBlocking(kotlinx.coroutines.Dispatchers.IO) { block() }
        else block()

    private fun request(req: Request): JSONObject = onIo {
        http.newCall(req).execute().use { res ->
            if (!res.isSuccessful) throw IOException("HTTP ${res.code}")
            JSONObject(res.body?.string().orEmpty().ifBlank { "{}" })
        }
    }
    private fun post(path: String, body: JSONObject = JSONObject(), bearer: String? = null): JSONObject {
        val req = Request.Builder().url(ORIGIN + path).post(body.toString().toRequestBody(jsonType))
        bearer?.let { req.header("Authorization","Bearer $it") }
        return request(req.build())
    }
    data class Pairing(val id: String,val secret: String,val url: String,val seconds: Int)
    fun start(): Pairing {
        val j=post("/api/start")
        val id=j.getString("id"); val url=j.getString("authorization_url")
        require(id.matches(Regex("[a-f0-9]{64}")) && url == "$ORIGIN/oauth/login?id=$id")
        return Pairing(id,j.getString("poll_secret"),url,j.optInt("expires_in",600))
    }
    fun poll(p: Pairing): JSONObject = post("/api/poll/${p.id}",bearer=p.secret)
    fun clearPair(p: Pairing) { runCatching { post("/api/ack/${p.id}",bearer=p.secret) } }
    @Synchronized fun accept(c: Context, obj: JSONObject) {
        if (!obj.optString("scope").split(" ").contains(SCOPE)) throw IOException("Missing full Drive authorization")
        val token=obj.getString("access_token")
        val refresh=obj.getString("refresh_token")
        require(token.isNotBlank() && refresh.isNotBlank() && refresh!="null")
        saveRefresh(c,refresh)
        access=token;expiry=System.currentTimeMillis()+obj.optLong("expires_in",3600)*1000
        notifyRoots(c)
    }
    @Synchronized fun token(c: Context): String {
        access?.let { if (System.currentTimeMillis()+60000<expiry) return it }
        val j=post("/api/refresh",JSONObject().put("refresh_token",refreshToken(c)))
        j.optString("refresh_token").takeIf { it.isNotBlank() && it!="null" }?.let { saveRefresh(c,it) }
        return j.getString("access_token").also { access=it;expiry=System.currentTimeMillis()+j.optLong("expires_in",3600)*1000 }
    }
    @Synchronized fun disconnect(c: Context) {
        if(connected(c)) post("/api/revoke",JSONObject().put("refresh_token",refreshToken(c)))
        prefs(c).edit().remove("refresh").apply();access=null;expiry=0;notifyRoots(c)
    }
    fun notifyRoots(c: Context) { c.contentResolver.notifyChange(android.provider.DocumentsContract.buildRootsUri(c.packageName+".private_drive"),null) }
    data class Item(val id: String,val name: String,val mime: String,val size: Long?,val modified: Long?,val parents: List<String>) {
        val folder get()=mime==FOLDER
    }
    private const val FIELDS="id,name,mimeType,size,modifiedTime,parents,trashed"
    private fun item(j: JSONObject): Item {
        val parents=j.optJSONArray("parents")
        return Item(j.getString("id"),j.getString("name"),j.getString("mimeType"),j.optString("size").toLongOrNull(),
            runCatching { java.time.Instant.parse(j.getString("modifiedTime")).toEpochMilli() }.getOrNull(),
            if(parents==null) emptyList() else (0 until parents.length()).map { parents.getString(it) })
    }
    private fun idPath(id:String): Uri.Builder {require(id=="root"||id.matches(Regex("[A-Za-z0-9_-]+")));return Uri.parse(API).buildUpon().appendPath(id)}
    private fun auth(c: Context,url:String)=Request.Builder().url(url).header("Authorization","Bearer "+token(c))
    fun details(c: Context,id:String):Item = item(request(auth(c,idPath(id).appendQueryParameter("fields",FIELDS).build().toString()).build()))
    fun children(c: Context,parent:String):List<Item>{
        require(parent=="root"||parent.matches(Regex("[A-Za-z0-9_-]+")))
        val result=ArrayList<Item>();var page:String?=null
        do {
            val u=Uri.parse(API).buildUpon().appendQueryParameter("q","'$parent' in parents and trashed = false")
                .appendQueryParameter("fields","nextPageToken,files($FIELDS)").appendQueryParameter("pageSize","100")
                .appendQueryParameter("orderBy","folder,name").apply { page?.let { appendQueryParameter("pageToken",it) } }.build()
            val obj=request(auth(c,u.toString()).build())
            val list=obj.optJSONArray("files")
            if(list!=null)for(i in 0 until list.length())result.add(item(list.getJSONObject(i)))
            page=obj.optString("nextPageToken").takeIf { it.isNotBlank() }
        }while(page!=null)
        return result
    }
    fun download(c: Context,id:String,out:OutputStream){
        val meta=details(c,id)
        require(!meta.folder)
        val url=if(meta.mime.startsWith("application/vnd.google-apps.")) idPath(id).appendPath("export").appendQueryParameter("mimeType","application/pdf")
            else idPath(id).appendQueryParameter("alt","media")
        onIo { http.newCall(auth(c,url.build().toString()).build()).execute().use { res ->
            if(!res.isSuccessful)throw IOException("HTTP ${res.code}")
            res.body?.byteStream()?.use { it.copyTo(out) } ?: throw IOException("No body")
        } }
    }
    fun uploadExisting(c:Context,id:String,file:File){
        val meta=details(c,id)
        require(!meta.folder && !meta.mime.startsWith("application/vnd.google-apps."))
        val uri=Uri.parse("https://www.googleapis.com/upload/drive/v3/files").buildUpon().appendPath(id).appendQueryParameter("uploadType","media").build()
        request(auth(c,uri.toString()).patch(file.asRequestBody("application/octet-stream".toMediaType())).build())
    }
    fun rename(c:Context,id:String,name:String)=request(auth(c,idPath(id).build().toString()).patch(JSONObject().put("name",name).toString().toRequestBody(jsonType)).build())
    fun trash(c:Context,id:String)=request(auth(c,idPath(id).build().toString()).patch(JSONObject().put("trashed",true).toString().toRequestBody(jsonType)).build())
    fun createFolder(c:Context,parent:String,name:String):String = create(c,parent,name,FOLDER)
    fun create(c:Context,parent:String,name:String,mime:String):String = request(auth(c,API).post(JSONObject().put("name",name).put("mimeType",mime).put("parents",org.json.JSONArray().put(parent)).toString().toRequestBody(jsonType)).build()).getString("id")
    fun move(c:Context,id:String,from:String,to:String):JSONObject = request(auth(c,idPath(id).appendQueryParameter("removeParents",from).appendQueryParameter("addParents",to).build().toString()).patch("{}".toRequestBody(jsonType)).build())
}
