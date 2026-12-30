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
internal data class LibreraPageWrapInfo(val token:Long,val subpageCount:Int)

/** App-side adapter; actual format/render implementations live in the removable engine module. */
internal class LibreraDoc private constructor(
    private val workspace: File,
    private var pdf: MuPdfSession?,
    private val comic: ComicSession?,
    private val djvu: DjvuSession?,
    private val sourceFile: File? = null,
    private val sourceType: LibreraFormat? = null,
    private val sourceW: Int = 0,
    private val sourceH: Int = 0,
    private val password: String = "",
    val isTextReflowable: Boolean = false
) : AutoCloseable {
    private val lock = Any()
    private var closed = false
    @Volatile private var currentPageCount = pdf?.pageCount() ?: comic?.pageCount() ?: djvu?.pageCount() ?: 0
    val pageCount: Int get() = currentPageCount
    val isPdfReflowCandidate: Boolean get() = sourceType == LibreraFormat.PDF
    private val reflowFile = File(workspace,"pdf-reflow.epub")
    private var reflowEnabled = false
    private var reflowFont = 18
    private var reflowWidth = sourceW
    private var reflowHeight = sourceH

    // Probe only a bounded sample on demand; don't offer reflow without proven selectable text.
    suspend fun hasPdfText(page:Int):Boolean = withContext(Dispatchers.IO) {
        if(!isPdfReflowCandidate)return@withContext false
        if(reflowEnabled)return@withContext true
        val n=pageCount
        if(n<=0)return@withContext false
        val samples=(listOf(page,0,1,2,n/4,n/2,n*3/4,n-1)).map{it.coerceIn(0,n-1)}.distinct()
        samples.any { p -> coroutineContext.ensureActive(); synchronized(lock) {
            !closed && LibreraPdfReflow.hasText(pdf?.text(p))
        }}
    }

    private fun proportionalPage(oldPage:Int,oldCount:Int,newCount:Int):Int =
        if(oldCount<=1||newCount<=1)0 else ((oldPage.toLong()*(newCount-1))/(oldCount-1)).toInt().coerceIn(0,newCount-1)

    private fun locate(session:MuPdfSession,oldPage:Int,oldCount:Int,hint:String):Int {
        val count=session.pageCount()
        val approx=proportionalPage(oldPage,oldCount,count)
        if(hint.isBlank())return approx
        return runCatching { session.findBookmarkPage(approx,hint,hint,32) }.getOrDefault(-1)
            .takeIf{it in 0 until count}?:approx
    }

    /** Change layout only on explicit reader action, with old renders drained by lock. */
    suspend fun setReflow(enabled:Boolean,font:Int,width:Int,height:Int,page:Int):Int = withContext(Dispatchers.IO) {
        val ctx=coroutineContext
        synchronized(lock) {
            check(!closed)
            ctx.ensureActive()
            // Keep PDF in its original layout regardless of saved EPUB preferences.
            if(isPdfReflowCandidate)return@synchronized page.coerceIn(0,pageCount-1)
            closePageWrapLocked()
            require(isTextReflowable)
            require(font in 12..48)
            if(!enabled&&!reflowEnabled)return@synchronized page.coerceIn(0,pageCount-1)
            val old=pdf?:throw IOException("No text reader")
            val oldCount=old.pageCount()
            val oldPage=page.coerceIn(0,oldCount-1)
            val hint=runCatching { old.bookmarkText(oldPage) }.getOrDefault("")
            val w=if(enabled)width.coerceAtLeast(64) else sourceW
            val h=if(enabled)height.coerceAtLeast(64) else sourceH
            val size=if(enabled)font else 18
            ctx.ensureActive()
            var next=old
            var originalPageHint:Int?=null
            if(isPdfReflowCandidate && enabled!=reflowEnabled) {
                if(enabled) {
                    // Conversion runs once into the private reader workspace. Original PDF remains open on failure.
                    if(!reflowFile.isFile) LibreraPdfReflow.convert(old,reflowFile) { ctx.ensureActive() }
                } else {
                    // Original source page corresponding to the last reflow chapter, when the native links resolve.
                    var low=0
                    var high=(originalPdfPageCount-1).coerceAtLeast(0)
                    while(low<=high) {
                        val mid=(low+high)/2
                        val linked=runCatching{old.linkPage("OEBPS/"+LibreraPdfReflow.pageHref(mid))}.getOrDefault(-1)
                        if(linked<0)break
                        if(linked<=oldPage){originalPageHint=mid;low=mid+1}else high=mid-1
                    }
                }
                if(enabled)originalPdfPageCount=oldCount
                ctx.ensureActive()
                old.close()
                val newFile=if(enabled)reflowFile else sourceFile?:throw IOException("Missing input")
                try {
                    next=MuPdfSession.open(newFile,File(workspace,"layout.accel"),enabled,w,h,size,if(enabled)"" else password,"")
                    pdf=next
                } catch(e:Throwable) {
                    // Keep the original active mode if a converted EPUB or reopen fails.
                    val previousFile=if(reflowEnabled)reflowFile else sourceFile?:throw e
                    pdf=MuPdfSession.open(previousFile,File(workspace,"layout.accel"),reflowEnabled,reflowWidth,reflowHeight,reflowFont,if(reflowEnabled)"" else password,"")
                    cache.evictAll();boundsCache.clear();throw e
                }
            } else {
                try { next.layout(w,h,size) }
                catch(e:Throwable) { runCatching{next.layout(reflowWidth,reflowHeight,reflowFont)};cache.evictAll();boundsCache.clear();throw e }
            }
            val count=next.pageCount()
            val anchor=if(isPdfReflowCandidate&&enabled&&!reflowEnabled)
                runCatching{next.linkPage("OEBPS/"+LibreraPdfReflow.pageHref(oldPage))}.getOrDefault(-1).takeIf{it in 0 until count}
            else originalPageHint?.takeIf{it in 0 until count}
            currentPageCount=count
            reflowEnabled=enabled;reflowFont=size;reflowWidth=w;reflowHeight=h
            cache.evictAll();boundsCache.clear()
            anchor?:locate(next,oldPage,oldCount,hint)
        }
    }
    private var originalPdfPageCount=0
    private var wrappedPage:MuPdfSession?=null
    private var wrappedToken=0L
    private val wrappedFile=File(workspace,"current-page.epub")
    private val wrappedAccel=File(workspace,"current-page.accel")

    private fun closePageWrapLocked(){
        runCatching{wrappedPage?.close()}
        wrappedPage=null
        wrappedToken++
        wrappedFile.delete();wrappedAccel.delete()
    }
    suspend fun closePageWrap(info:LibreraPageWrapInfo)=withContext(Dispatchers.IO){synchronized(lock){if(info.token==wrappedToken)closePageWrapLocked()}}

    /** Own at most ONE temporary secondary context, never convert another source page in advance. */
    suspend fun preparePageWrap(page:Int,font:Int,width:Int,height:Int):LibreraPageWrapInfo?=withContext(Dispatchers.IO){
        val ctx=coroutineContext
        synchronized(lock){
            check(!closed)
            ctx.ensureActive()
            closePageWrapLocked()
            if(!LibreraPageWrapFeature.ENABLED||isPdfReflowCandidate||reflowEnabled||!isTextReflowable)return@synchronized null
            val baseline=pdf?:return@synchronized null
            if(page !in 0 until baseline.pageCount())return@synchronized null
            // Whole-book PDF conversion is no longer used in this mode.
            if(isPdfReflowCandidate)reflowFile.delete()
            try{
                if(!LibreraPageReflow.convert(baseline,page,wrappedFile){ctx.ensureActive()}) {
                    closePageWrapLocked();return@synchronized null
                }
                ctx.ensureActive()
                val secondary=baseline.openTemporaryPage(wrappedFile,wrappedAccel,width.coerceAtLeast(64),height.coerceAtLeast(64),font.coerceIn(12,48))
                wrappedPage=secondary
                ctx.ensureActive()
                if(secondary.pageCount()>256){closePageWrapLocked();return@synchronized null}
                LibreraPageWrapInfo(wrappedToken,secondary.pageCount())
            }catch(e:kotlinx.coroutines.CancellationException){closePageWrapLocked();throw e}
            catch(e:Exception){closePageWrapLocked();null}
            catch(e:OutOfMemoryError){closePageWrapLocked();null}
        }
    }
    suspend fun renderWrapped(info:LibreraPageWrapInfo,index:Int,w:Int,h:Int):Bitmap?=withContext(Dispatchers.IO){
        synchronized(lock){
            if(closed||info.token!=wrappedToken)return@synchronized null
            val secondary=wrappedPage?:return@synchronized null
            if(index !in 0 until secondary.pageCount())return@synchronized null
            val b=secondary.bounds(index)
            val fit=minOf(w.toFloat()/b.width(),h.toFloat()/b.height())
            val width=ceil(b.width()*fit).toInt().coerceIn(1,w)
            val height=ceil(b.height()*fit).toInt().coerceIn(1,h)
            secondary.render(index,width,height,floatArrayOf(width/b.width(),0f,0f,height/b.height(),-b.left*width/b.width(),-b.top*height/b.height()))
        }
    }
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
    fun readingLayoutKey(): String = if (reflowEnabled) "book:$reflowFont:$reflowWidth:$reflowHeight" else "original"

    suspend fun restoreReadingPosition(position: ReadingPosition): Int = withContext(Dispatchers.IO) {
        synchronized(lock) {
            if (closed || pageCount <= 0) return@synchronized 0
            if (position.layout == readingLayoutKey() && position.pageCount == pageCount) {
                return@synchronized position.clamped(pageCount)
            }
            if (!isTextReflowable || isPdfReflowCandidate) return@synchronized position.clamped(pageCount)
            val session = pdf ?: return@synchronized position.clamped(pageCount)
            locate(session, position.page, position.pageCount, position.hint)
        }
    }

    suspend fun bookmarkHint(page:Int):String = withContext(Dispatchers.IO){synchronized(lock){pdf?.bookmarkText(page).orEmpty()}}
    suspend fun resolveBookmark(page:Int,hint:String):Int=withContext(Dispatchers.IO){synchronized(lock){
        if(hint.isBlank())page.coerceIn(0,pageCount-1) else runCatching{pdf?.findBookmarkPage(page,hint,hint,10)?:page}.getOrDefault(page).takeIf{it in 0 until pageCount}?:page.coerceIn(0,pageCount-1)
    }}
    override fun close() {
        synchronized(lock) {
            if(closed)return
            closed=true
            closePageWrapLocked()
            runCatching{pdf?.close()};runCatching{comic?.close()};runCatching{djvu?.close()}
            cache.evictAll();boundsCache.clear()
            workspace.deleteRecursively()
        }
    }
    companion object {
        /** Exclude EPUBs explicitly declaring fixed/pre-paginated layout. */
        private fun isFixedEpub(file:File):Boolean = runCatching {
            java.util.zip.ZipFile(file).use { zip ->
                zip.entries().asSequence().filter { !it.isDirectory&&it.name.endsWith(".opf",ignoreCase=true)&&it.size in 1..2_000_000 }
                    .any { entry ->
                        val opf=zip.getInputStream(entry).bufferedReader(Charsets.UTF_8).use{it.readText()}
                        Regex("""(?is)<meta\b[^>]*property\s*=\s*["']rendition:layout["'][^>]*>\s*pre-paginated\s*</meta>""").containsMatchIn(opf) ||
                        Regex("""(?is)<meta\b[^>]*name\s*=\s*["']fixed-layout["'][^>]*content\s*=\s*["']true["']""").containsMatchIn(opf)
                    }
            }
        }.getOrDefault(false)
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
                            val lw=layoutW.coerceAtLeast(64);val lh=layoutH.coerceAtLeast(64)
                            LibreraDoc(workspace,MuPdfSession.open(actual,File(workspace,"layout.accel"),type.reflowable,lw,lh,18,password,""),null,null,
                                sourceFile=actual,sourceType=type,sourceW=lw,sourceH=lh,password=password,
                                isTextReflowable=type.reflowable && !isFixedEpub(actual))

                        }
                    }
                    coroutineContext.ensureActive();result
                }catch(e:Throwable){result?.close()?:workspace.deleteRecursively();throw e}
            }
    }
}
