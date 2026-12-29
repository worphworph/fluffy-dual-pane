package test.foliate.smoke

import android.annotation.SuppressLint
import android.os.Bundle
import android.content.Intent
import android.os.SystemClock
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.KeyEvent
import android.webkit.*
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import app.fluffy.ui.viewers.integrated.FoliateOutlineDialog
import app.fluffy.ui.viewers.integrated.FoliateOutlineItem
import app.fluffy.ui.viewers.integrated.FoliateProgressCounter
import app.fluffy.ui.viewers.integrated.FoliateCounterActions
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.*
import androidx.compose.ui.viewinterop.AndroidView
import org.json.JSONObject
import org.json.JSONTokener
import java.io.ByteArrayInputStream

private const val HOST = "fluffy-reader.invalid"
private const val ENTRY = "https://fluffy-reader.invalid/static/reader.html"
private const val CSP = "default-src 'none'; script-src 'self'; style-src 'self' 'unsafe-inline' blob:; img-src 'self' blob: data:; font-src 'self' blob: data:; media-src 'self' blob: data:; frame-src blob:; connect-src 'self'; object-src 'none'; base-uri 'none'; form-action 'none'"
private const val TAG = "FoliateSmoke"
class MainActivity : ComponentActivity() {
    private val handler=Handler(Looper.getMainLooper())
    private val toolbarFocus=FocusRequester()
    private val counterFocus=FocusRequester()
    private var counterFocused by mutableStateOf(false)
    private var progress by mutableStateOf(0.0)
    private var scale by mutableStateOf(1.0)
    private var dark by mutableStateOf(false)
    private var keep by mutableStateOf(false)
    private var web:WebView?=null
    private lateinit var book:ByteArray
    private var started=false
    private var ready by mutableStateOf(false)
    private var outlineOpen by mutableStateOf(false)
    private var failed by mutableStateOf(false)
    private var revision=-1
    private var tocTarget:String?=null
    private var visualReported=false
    private var stage=""
    private val poll=object:Runnable {
        override fun run() {
            val w=web ?: return
            if(failed)return
            w.evaluateJavascript("window.fluffyReader ? window.fluffyReader.snapshot($revision) : null"){raw->
                if(raw.isNullOrBlank()||raw=="null")return@evaluateJavascript
                val json=(JSONTokener(raw).nextValue() as? String)?.let(::JSONObject) ?: return@evaluateJavascript
                revision=json.optInt("revision",-1)
                val nextStage=json.optString("phase")
                if(nextStage!=stage){stage=nextStage;Log.i(TAG,"stage=$stage")}
                if(json.optString("error").isNotEmpty()){
                    Log.e(TAG,"reader failed "+json.optString("failure"));failed=true
                }
                if(json.optBoolean("ready")){
                    progress=json.optDouble("progress",0.0)
                    tocTarget=json.optJSONArray("toc")?.optJSONObject(1)?.optString("target")
                    ready=true
                    if(!visualReported){visualReported=true;reportGeometry(w,"initial")}
                }
            }
            handler.postDelayed(this,500)
        }
    }
    override fun onCreate(savedInstanceState:Bundle?){
        super.onCreate(savedInstanceState)
        book=assets.open("neutral.epub").use{it.readBytes()}
        Log.i(TAG,"provider="+WebView.getCurrentWebViewPackage()?.versionName)
        setContent { MaterialTheme(colorScheme=lightColorScheme(primary=Color(0xFF00CC99),onPrimary=Color.Black)) { Screen() } }
    }
    @OptIn(ExperimentalMaterial3Api::class)
    @Composable private fun Screen(){
        LaunchedEffect(Unit){withFrameNanos{};runCatching{toolbarFocus.requestFocus()}}
        LaunchedEffect(ready){
            if(ready){withFrameNanos{};runCatching{counterFocus.requestFocus()}}
        }
        Scaffold(topBar={
            TopAppBar(modifier=Modifier.onPreviewKeyEvent { e ->
                if(!counterFocused&&e.key==Key.DirectionDown&&e.type==KeyEventType.KeyDown){if(ready)counterFocus.requestFocus();true}
                else !counterFocused&&e.key==Key.DirectionDown&&e.type==KeyEventType.KeyUp
            },title={
                if(ready) FoliateProgressCounter(progress,counterFocus,false,FoliateCounterActions(
                    step={delta->Log.i(TAG,"page_step=$delta");web?.evaluateJavascript("window.fluffyReader.turn($delta)",null)},
                    pan={dx,dy->Log.i(TAG,"pan=$dx,$dy")},
                    scale={delta->scale=(scale+delta).coerceIn(.7,2.5);applyPalette()},
                    toggleScale={scale=if(scale>1.01)1.0 else 1.6;Log.i(TAG,"scale=$scale");applyPalette()},
                    jump={Log.i(TAG,"counter_jump");outlineOpen=true}
                ),onFocused={focused->counterFocused=focused;if(focused)Log.i(TAG,"focus=counter")}) else Text("Neutral Foliate Android test")
            },navigationIcon={
                TextButton(onClick={outlineOpen=true},modifier=Modifier.focusRequester(toolbarFocus).onFocusChanged{
                    if(it.isFocused)Log.i(TAG,"focus=toolbar")
                }){Text("Contents")}
            },actions={
                TextButton(onClick={dark=!dark;Log.i(TAG,"palette="+if(dark)if(keep)"preserve" else "sepia" else "light");applyPalette()},
                    modifier=Modifier.onFocusChanged{if(it.isFocused)Log.i(TAG,"focus=night")}){Text("Night")}
                TextButton(onClick={keep=!keep;Log.i(TAG,"keep=$keep");applyPalette()},
                    modifier=Modifier.onFocusChanged{if(it.isFocused)Log.i(TAG,"focus=keep")}){Text("Keep colors")}
            })
        }){padding->
            Box(Modifier.fillMaxSize().padding(padding),contentAlignment=Alignment.Center){
                AndroidView(factory={createWebView()},modifier=Modifier.fillMaxSize(),onRelease={v->v.stopLoading();v.destroy()})
                if(failed)Text("Reader error") else if(!ready)CircularWavyProgressIndicator()
            }
        }
        if(outlineOpen){
            val rows=remember{List(80){i->FoliateOutlineItem("Neutral chapter ${i+1}",i%4)}}
            FoliateOutlineDialog("Contents","Close",rows,onChoose={index->
                Log.i(TAG,"toc_selected=$index")
                outlineOpen=false
                runCatching{counterFocus.requestFocus()}
            },onDismiss={outlineOpen=false;runCatching{counterFocus.requestFocus()}},
                onRowFocused={index->Log.i(TAG,"toc_focus=$index ")})
        }
    }
    private fun ownOrigin(url:android.net.Uri)=url.scheme=="https"&&url.host==HOST&&url.port in listOf(-1,443)
    private fun error(code:Int,msg:String)=WebResourceResponse("text/plain","UTF-8",code,msg,mapOf("Cache-Control" to "no-store"),ByteArrayInputStream(msg.toByteArray()))
    private fun localRequest(request:WebResourceRequest):WebResourceResponse?{
        val url=request.url
        if(url.scheme=="blob"||url.scheme=="data")return null
        if(!ownOrigin(url)||request.method!="GET")return error(403,"Forbidden")
        return try{
            if(url.path=="/slice"){
                val start=url.getQueryParameter("start")?.toIntOrNull()?:return error(400,"Invalid range")
                val end=url.getQueryParameter("end")?.toIntOrNull()?:return error(400,"Invalid range")
                if(start<0||end<start||end>book.size)return error(416,"Range not satisfiable")
                WebResourceResponse("application/octet-stream",null,200,"OK",
                    mapOf("Cache-Control" to "no-store","Content-Length" to (end-start).toString()),
                    ByteArrayInputStream(book,start,end-start))
            }else{
                val path=url.path?.removePrefix("/static/").orEmpty()
                if(url.path?.startsWith("/static/")!=true||path.contains("..")||!path.matches(Regex("[A-Za-z0-9_./-]+")))return error(404,"Not found")
                val mime=when{path.endsWith(".html")->"text/html";path.endsWith(".css")->"text/css";else->"text/javascript"}
                WebResourceResponse(mime,"UTF-8",200,"OK",mapOf("Content-Security-Policy" to CSP,
                    "X-Content-Type-Options" to "nosniff","Cache-Control" to "no-store"),assets.open("integrated-reader/$path"))
            }
        }catch(_:Exception){error(500,"Read failed")}
    }
    @SuppressLint("SetJavaScriptEnabled")
    private fun createWebView():WebView=WebView(this).apply{
        web=this
        settings.javaScriptEnabled=true
        settings.allowFileAccess=false
        settings.allowContentAccess=false
        settings.javaScriptCanOpenWindowsAutomatically=false
        settings.domStorageEnabled=false
        settings.setSupportMultipleWindows(false)
        settings.mixedContentMode=WebSettings.MIXED_CONTENT_NEVER_ALLOW
        CookieManager.getInstance().setAcceptThirdPartyCookies(this,false)
        isFocusable=false
        isFocusableInTouchMode=false
        setOnFocusChangeListener{_,focused->if(focused)Log.i(TAG,"focus=webview")}
        webChromeClient=object:WebChromeClient(){
            override fun onConsoleMessage(message:ConsoleMessage):Boolean {
                if(message.messageLevel() in setOf(ConsoleMessage.MessageLevel.ERROR,ConsoleMessage.MessageLevel.WARNING))
                    Log.w(TAG,"console="+message.message().take(250))
                return true
            }
        }
        webViewClient=object:WebViewClient(){
            override fun shouldInterceptRequest(view:WebView,request:WebResourceRequest)=localRequest(request)
            override fun shouldOverrideUrlLoading(view:WebView,request:WebResourceRequest)=
                if(request.isForMainFrame)request.url.toString()!=ENTRY else !ownOrigin(request.url)&&request.url.scheme !in setOf("blob","data")
            override fun onPageFinished(view:WebView,url:String){if(url==ENTRY&&!started)start(view)}
            override fun onReceivedError(view:WebView,request:WebResourceRequest,e:WebResourceError){
                if(request.isForMainFrame){Log.e(TAG,"main-frame error="+e.errorCode);failed=true}
            }
        }
        addOnLayoutChangeListener{v,l,t,r,b,ol,ot,or,ob->
            if(started && (r-l!=or-ol || b-t!=ob-ot) && v.width>0 && v.height>0)
                updateViewport(this)
        }
        loadUrl(ENTRY)
        this@MainActivity.handler.post(poll)
    }
    private fun updateViewport(view:WebView){
        if(view.width>0 && view.height>0)
            view.evaluateJavascript("if(window.fluffyReader)window.fluffyReader.setViewport(${view.width},${view.height})",null)
    }
    private fun start(view:WebView,attempt:Int=0){
        if(started||failed||web!==view)return
        view.evaluateJavascript("typeof window.fluffyReader === 'object'"){available->
            if(available=="true" && view.width>0 && view.height>0){
                started=true;Log.i(TAG,"engine_ready")
                view.evaluateJavascript("window.fluffyReader.setViewport(${view.width},${view.height});window.fluffyReader.open('neutral.epub',${book.size},'application/octet-stream','',1,false)",null)
            }else if(attempt<60)handler.postDelayed({start(view,attempt+1)},150)
            else{failed=true;Log.e(TAG,"module unavailable")}
        }
    }
    private fun reportGeometry(w:WebView,label:String){
        val script="""(()=>{const host=document.querySelector('foliate-view'),renderer=host?.renderer,doc=renderer?.getContents()?.[0]?.doc;const rect=e=>{if(!e)return null;const r=e.getBoundingClientRect();return [r.x,r.y,r.width,r.height].map(Math.round)};return {host:rect(host),renderer:rect(renderer),frame:rect(doc?.defaultView?.frameElement),body:rect(doc?.body),fixture:doc?.body?.textContent?.includes('Neutral EPUB rendering fixture'),chapter2:doc?.body?.textContent?.includes('fixture 2')}})()"""
        w.evaluateJavascript(script){raw->
            Log.i(TAG,"geometry=$label native=${w.width}x${w.height} visible=${w.visibility} hw=${w.isHardwareAccelerated} data=$raw")
            w.postVisualStateCallback(System.nanoTime(),object:WebView.VisualStateCallback(){
                override fun onComplete(requestId:Long){Log.i(TAG,"visual=$label")}
            })
        }
    }
    private fun applyPalette(){
        web?.evaluateJavascript("window.fluffyReader.style($scale,$dark,$keep)",null)
    }
    override fun onNewIntent(intent:Intent){
        super.onNewIntent(intent)
        if(intent.getBooleanExtra("neutral_long_ok",false)){
            val down=SystemClock.uptimeMillis()
            dispatchKeyEvent(KeyEvent(down,down,KeyEvent.ACTION_DOWN,KeyEvent.KEYCODE_DPAD_CENTER,0))
            handler.postDelayed({
                dispatchKeyEvent(KeyEvent(down,SystemClock.uptimeMillis(),KeyEvent.ACTION_UP,KeyEvent.KEYCODE_DPAD_CENTER,0))
            },650)
        }
    }

}
