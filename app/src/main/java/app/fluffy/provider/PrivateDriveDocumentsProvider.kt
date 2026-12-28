package app.fluffy.provider

import android.database.Cursor
import android.database.MatrixCursor
import android.os.CancellationSignal
import android.os.HandlerThread
import android.os.Handler
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import android.provider.DocumentsContract.Root
import android.provider.DocumentsProvider
import app.fluffy.R
import app.fluffy.drive.PrivateDrive
import java.io.File
import java.io.FileNotFoundException

class PrivateDriveDocumentsProvider : DocumentsProvider() {
    // Bounded metadata cache: populates on directory listing, avoids per-row HTTP requests.
    private val metadata = android.util.LruCache<String, PrivateDrive.Item>(2048)
    private val observedParents = android.util.LruCache<String, String>(2048)
    private fun mainThread() = Looper.myLooper() == Looper.getMainLooper()
    private fun sameProcess() = android.os.Binder.getCallingUid() == android.os.Process.myUid()
    private fun cachedDescendant(parent: String, child: String): Boolean {
        var current = child
        val seen = HashSet<String>()
        repeat(128) {
            if (current == parent) return true
            if (!seen.add(current)) return false
            current = observedParents.get(current) ?: return false
        }
        return false
    }
    private val rootsProjection=arrayOf(Root.COLUMN_ROOT_ID,Root.COLUMN_DOCUMENT_ID,Root.COLUMN_TITLE,Root.COLUMN_SUMMARY,Root.COLUMN_FLAGS,Root.COLUMN_ICON,Root.COLUMN_MIME_TYPES)
    private val docProjection=arrayOf(Document.COLUMN_DOCUMENT_ID,Document.COLUMN_DISPLAY_NAME,Document.COLUMN_MIME_TYPE,Document.COLUMN_SIZE,Document.COLUMN_LAST_MODIFIED,Document.COLUMN_FLAGS)
    private val uploadHandler by lazy { Handler(HandlerThread("fluffy-drive-upload").apply { start() }.looper) }
    override fun onCreate()=true
    private fun ctx()=context?:throw FileNotFoundException("Provider unavailable")
    override fun queryRoots(projection:Array<out String>?):Cursor {
        val c=MatrixCursor(projection?:rootsProjection)
        if(PrivateDrive.connected(ctx()))c.newRow().apply {
            add(Root.COLUMN_ROOT_ID,"root");add(Root.COLUMN_DOCUMENT_ID,"root")
            add(Root.COLUMN_TITLE,"Google Drive (Fluffy)");add(Root.COLUMN_SUMMARY,"Fluffy Private")
            add(Root.COLUMN_FLAGS,Root.FLAG_SUPPORTS_IS_CHILD or Root.FLAG_SUPPORTS_CREATE);add(Root.COLUMN_ICON,R.mipmap.ic_launcher);add(Root.COLUMN_MIME_TYPES,"*/*")
        }
        return c
    }
    private fun include(c:MatrixCursor,d:PrivateDrive.Item,id:String=d.id){
        val nativeDoc=d.mime.startsWith("application/vnd.google-apps.")&&!d.folder
        val row=c.newRow()
        row.add(Document.COLUMN_DOCUMENT_ID,id)
        row.add(Document.COLUMN_DISPLAY_NAME,if(id=="root")"Google Drive" else if(nativeDoc)d.name+".pdf" else d.name)
        row.add(Document.COLUMN_MIME_TYPE,if(d.folder)Document.MIME_TYPE_DIR else if(nativeDoc)"application/pdf" else d.mime)
        row.add(Document.COLUMN_SIZE,d.size)
        row.add(Document.COLUMN_LAST_MODIFIED,d.modified)
        val changes=if(id=="root")0 else Document.FLAG_SUPPORTS_DELETE or Document.FLAG_SUPPORTS_RENAME or Document.FLAG_SUPPORTS_MOVE
        val flags=changes or (if(d.folder) Document.FLAG_DIR_SUPPORTS_CREATE else if(!nativeDoc) Document.FLAG_SUPPORTS_WRITE else 0)
        row.add(Document.COLUMN_FLAGS,flags)
    }
    override fun queryDocument(documentId:String,projection:Array<out String>?):Cursor {
        val c=MatrixCursor(projection?:docProjection)
        if (!PrivateDrive.connected(ctx())) throw FileNotFoundException("Google Drive disconnected")
        val item = if (documentId == "root") PrivateDrive.Item("root", "Google Drive", PrivateDrive.FOLDER, null, null, emptyList())
            else metadata.get(documentId) ?: if (mainThread()) throw FileNotFoundException("Drive metadata not cached")
            else PrivateDrive.details(ctx(), documentId).also { metadata.put(documentId, it) }
        include(c,item,documentId)
        return c
    }
    override fun queryChildDocuments(parentDocumentId:String,projection:Array<out String>?,sortOrder:String?):Cursor{
        val c=MatrixCursor(projection?:docProjection)
        if (mainThread()) throw FileNotFoundException("Drive listing requires background thread")
        PrivateDrive.children(ctx(),parentDocumentId).forEach{metadata.put(it.id,it);observedParents.put(it.id,parentDocumentId);include(c,it)}
        return c
    }
    override fun isChildDocument(parentDocumentId:String,documentId:String):Boolean{
        if(parentDocumentId==documentId)return true
        // Only the owner app can use its just-observed local metadata. External SAF grant checks remain authoritative.
        if (sameProcess() && cachedDescendant(parentDocumentId,documentId)) return true
        // Never block the UI with a synchronous permission verification network request.
        if (mainThread()) return false
        return runCatching {
            val rootId=if(parentDocumentId=="root")PrivateDrive.details(ctx(),"root").id else parentDocumentId
            val visited=HashSet<String>();val queue=ArrayDeque<String>();queue.add(documentId)
            while(queue.isNotEmpty() && visited.size<128){
                val id=queue.removeFirst();if(!visited.add(id))continue
                if(id==rootId)return@runCatching true
                queue.addAll(PrivateDrive.details(ctx(),id).parents)
            }
            false
        }.getOrDefault(false)
    }
    override fun openDocument(documentId:String,mode:String,signal:CancellationSignal?):ParcelFileDescriptor{
        val write=mode.contains("w")
        val metadata=PrivateDrive.details(ctx(),documentId)
        if(metadata.folder || (write && metadata.mime.startsWith("application/vnd.google-apps.")))throw FileNotFoundException("Unsupported document operation")
        signal?.throwIfCanceled()
        val temp=File.createTempFile("private-drive-",".tmp",ctx().cacheDir)
        try {
            if(!write || (mode.contains("r") && !mode.contains("t")) || mode.contains("a"))
                temp.outputStream().use{PrivateDrive.download(ctx(),documentId,it)}
            signal?.throwIfCanceled()
            if(!write)return ParcelFileDescriptor.open(temp,ParcelFileDescriptor.MODE_READ_ONLY,Handler(Looper.getMainLooper())){temp.delete()}
            return ParcelFileDescriptor.open(temp,ParcelFileDescriptor.parseMode(mode),uploadHandler){ error ->
                if(error!=null){temp.delete()} else {
                    try{PrivateDrive.uploadExisting(ctx(),documentId,temp);this@PrivateDriveDocumentsProvider.metadata.remove(documentId);temp.delete();PrivateDrive.notifyRoots(ctx())}
                    catch(_:Exception){Handler(Looper.getMainLooper()).post{
                        android.widget.Toast.makeText(ctx(),"Google Drive: nie udało się przesłać pliku",android.widget.Toast.LENGTH_LONG).show()
                    }}
                }
            }
        }catch(e:Exception){temp.delete();throw FileNotFoundException("Could not download Drive file").apply{initCause(e)}}
    }
    override fun createDocument(parentDocumentId:String,mimeType:String,displayName:String):String {
        require(displayName.isNotBlank())
        return PrivateDrive.create(ctx(),parentDocumentId,displayName,if(mimeType==Document.MIME_TYPE_DIR)PrivateDrive.FOLDER else mimeType)
    }
    override fun renameDocument(documentId:String,displayName:String):String{
        require(documentId!="root" && displayName.isNotBlank())
        PrivateDrive.rename(ctx(),documentId,displayName)
        metadata.remove(documentId)
        return documentId
    }
    override fun deleteDocument(documentId:String){
        require(documentId!="root")
        PrivateDrive.trash(ctx(),documentId)
        metadata.remove(documentId)
        observedParents.remove(documentId)
    }
    override fun moveDocument(sourceDocumentId:String,sourceParentDocumentId:String,targetParentDocumentId:String):String{
        require(sourceDocumentId!="root")
        val from=if(sourceParentDocumentId=="root")PrivateDrive.details(ctx(),"root").id else sourceParentDocumentId
        val to=if(targetParentDocumentId=="root")PrivateDrive.details(ctx(),"root").id else targetParentDocumentId
        PrivateDrive.move(ctx(),sourceDocumentId,from,to)
        metadata.remove(sourceDocumentId)
        observedParents.remove(sourceDocumentId)
        return sourceDocumentId
    }
}
