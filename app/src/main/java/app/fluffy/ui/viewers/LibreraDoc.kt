package app.fluffy.ui.viewers

import android.content.Context
import android.graphics.Bitmap
import android.graphics.RectF
import android.net.Uri
import android.util.LruCache
import androidx.compose.ui.geometry.Offset
import app.fluffy.io.DocumentController
import app.fluffy.io.SafIo
import app.fluffy.librera.engine.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.ensureActive
import kotlin.coroutines.coroutineContext
import java.io.File
import java.io.IOException
import java.util.UUID
import kotlin.math.ceil
import kotlin.math.floor

internal data class LibreraViewportRequest(
    val pageIndex: Int, val width: Int, val height: Int, val zoom: Float, val offset: Offset,
    val wholePage: Boolean = false
)
internal data class LibreraViewportTile(val bitmap: Bitmap, val left: Int, val top: Int)

internal data class LibreraOutlineRow(val title: String, val page: Int, val depth: Int)

/** App-side adapter; actual format/render implementations live in the removable engine module. */
internal class LibreraDoc private constructor(
    private val workspace: File,
    private val pdf: MuPdfSession?,
    private val comic: ComicSession?,
    private val djvu: DjvuSession?
) : AutoCloseable {
    private val lock = Any()
    private var closed = false
    val pageCount: Int = pdf?.pageCount() ?: comic?.pageCount() ?: djvu?.pageCount() ?: 0
    val canSearch: Boolean get() = pdf != null || djvu != null
    val canOutline: Boolean get() = pdf != null || djvu != null
    private val boundsCache = LinkedHashMap<Int, RectF>()
    private val cache = object : LruCache<String, Bitmap>(8 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }
    private fun bounds(page: Int): RectF {
        check(!closed)
        return boundsCache[page] ?: (pdf?.bounds(page) ?: comic?.bounds(page) ?: djvu?.bounds(page)
            ?: throw IOException("No reader session")).also {
            if (boundsCache.size >= 64) boundsCache.remove(boundsCache.keys.first())
            boundsCache[page] = it
        }
    }
    private fun renderTile(page: Int, width: Int, height: Int, matrix: FloatArray, slice: RectF): Bitmap =
        pdf?.render(page, width, height, matrix) ?: comic?.render(page,width,height,slice)
        ?: djvu?.render(page,width,height,slice) ?: throw IOException("No reader session")
    suspend fun render(pageIndex: Int, viewportW: Int, viewportH: Int): Bitmap =
        withContext(Dispatchers.IO) { synchronized(lock) {
            val b = bounds(pageIndex)
            val fit = minOf(viewportW.toFloat() / b.width(), viewportH.toFloat() / b.height())
            val w = ceil(b.width() * fit).toInt().coerceIn(1, viewportW)
            val h = ceil(b.height() * fit).toInt().coerceIn(1, viewportH)
            val key = "$pageIndex@$w x $h"
            cache.get(key)?.let { return@synchronized it }
            renderTile(pageIndex,w,h,floatArrayOf(w/b.width(),0f,0f,h/b.height(),-b.left*w/b.width(),-b.top*h/b.height()),RectF(0f,0f,1f,1f)).also { cache.put(key,it) }
        } }
    suspend fun renderVisible(request: LibreraViewportRequest): LibreraViewportTile? =
        withContext(Dispatchers.IO) { synchronized(lock) {
            val b = bounds(request.pageIndex)
            val fit = minOf(request.width.toFloat()/b.width(),request.height.toFloat()/b.height())
            val scale = fit*request.zoom
            val fullW = b.width()*scale
            val fullH = b.height()*scale
            val left = (request.width-fullW)/2f+request.offset.x
            val top = (request.height-fullH)/2f+request.offset.y
            val padX = (request.width/4).coerceAtMost(512)
            val padY = (request.height/4).coerceAtMost(512)
            val whole = request.wholePage && (ceil(fullW).toLong()+2)*(ceil(fullH).toLong()+2)<=8_000_000L
            val x0 = if(whole) floor(left).toInt() else floor(left).toInt().coerceIn(-padX,request.width+padX)
            val y0 = if(whole) floor(top).toInt() else floor(top).toInt().coerceIn(-padY,request.height+padY)
            val x1 = if(whole) ceil(left+fullW).toInt() else ceil(left+fullW).toInt().coerceIn(-padX,request.width+padX)
            val y1 = if(whole) ceil(top+fullH).toInt() else ceil(top+fullH).toInt().coerceIn(-padY,request.height+padY)
            val w=x1-x0; val h=y1-y0
            if(w<=0||h<=0||w.toLong()*h>8_000_000L)return@synchronized null
            val matrix=floatArrayOf(scale,0f,0f,scale,left-x0-b.left*scale,top-y0-b.top*scale)
            val slice=RectF(((x0-left)/fullW).coerceIn(0f,1f),((y0-top)/fullH).coerceIn(0f,1f),((x1-left)/fullW).coerceIn(0f,1f),((y1-top)/fullH).coerceIn(0f,1f))
            LibreraViewportTile(renderTile(request.pageIndex,w,h,matrix,slice),x0,y0)
        } }
    suspend fun outline(): List<LibreraOutlineRow> = withContext(Dispatchers.IO) { synchronized(lock) {
        (pdf?.outline() ?: djvu?.outline() ?: emptyList()).map { LibreraOutlineRow(it.title,it.page,it.depth) }
    } }
    suspend fun search(query: String): List<Int> = withContext(Dispatchers.IO) {
        val needle=query.trim(); if(needle.isEmpty())return@withContext emptyList()
        val result=mutableListOf<Int>()
        for(i in 0 until pageCount){
            coroutineContext.ensureActive()
            val found=synchronized(lock) { !closed && (pdf?.text(i)?.contains(needle,ignoreCase=true) ?: (djvu?.search(i,needle)?.isNotEmpty()==true)) }
            if(found)result.add(i)
        }
        result
    }
    suspend fun bookmarkHint(page:Int):String = withContext(Dispatchers.IO){synchronized(lock){pdf?.bookmarkText(page).orEmpty()}}
    suspend fun resolveBookmark(page:Int,hint:String):Int=withContext(Dispatchers.IO){synchronized(lock){
        if(hint.isBlank())page.coerceIn(0,pageCount-1) else runCatching{pdf?.findBookmarkPage(page,hint,hint,10)?:page}.getOrDefault(page).takeIf{it in 0 until pageCount}?:page.coerceIn(0,pageCount-1)
    }}
    override fun close() {
        synchronized(lock) {
            if(closed)return
            closed=true
            runCatching{pdf?.close()};runCatching{comic?.close()};runCatching{djvu?.close()}
            cache.evictAll();boundsCache.clear()
            workspace.deleteRecursively()
        }
    }
    companion object {
        suspend fun open(context: Context,io:SafIo,uri:Uri,name:String,layoutW:Int,layoutH:Int,password:String=""): LibreraDoc =
            withContext(Dispatchers.IO) {
                val type=LibreraFormat.ofName(name) ?: throw IOException("Unsupported document format")
                val workspace=File(context.cacheDir,"librera-session-"+UUID.randomUUID()).also{check(it.mkdirs())}
                var result:LibreraDoc?=null
                try {
                    val direct=DocumentController.directFile(uri)?.takeIf{it.isFile&&it.canRead()}
                    val file=direct ?: File(workspace,"source."+LibreraFormat.extension(name)).also{ out ->
                        io.openIn(uri).use{input->out.outputStream().use{output->
                            val buffer=ByteArray(65536)
                            while(true){coroutineContext.ensureActive();val n=input.read(buffer);if(n<0)break;if(n>0)output.write(buffer,0,n)}
                        }}
                    }
                    result=when(type){
                        LibreraFormat.COMIC -> LibreraDoc(workspace,null,ComicSession.open(file),null)
                        LibreraFormat.DJVU -> LibreraDoc(workspace,null,null,DjvuSession.open(file))
                        else -> {
                            val actual=if(type.convert)LibreraConverters.toEpub(file,LibreraFormat.extension(name),File(workspace,"converted.epub")) else file
                            LibreraDoc(workspace,MuPdfSession.open(actual,File(workspace,"layout.accel"),type.reflowable,layoutW.coerceAtLeast(64),layoutH.coerceAtLeast(64),18,password,""),null,null)
                        }
                    }
                    coroutineContext.ensureActive();result
                }catch(e:Throwable){result?.close()?:workspace.deleteRecursively();throw e}
            }
    }
}
