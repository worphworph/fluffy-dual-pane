package app.fluffy.librera.engine;

import android.graphics.Bitmap;
import android.graphics.RectF;
import org.ebookdroid.droids.mupdf.codec.*;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/** Host session for the actual patched Librera native JNI. No initialization until explicitly opened. */
public final class MuPdfSession implements AutoCloseable {
    private static final Object NATIVE_LOCK = new Object();
    private static MuPdfSession primary;
    private static MuPdfSession pageSecondary;
    private final boolean secondary;
    private long document;
    private int pageCount;
    private final File accelerator;
    private final boolean reflowable;
    private MuPdfSession(long document, File accelerator, boolean reflowable,boolean secondary) {
        this.document=document; this.accelerator=accelerator; this.reflowable=reflowable;this.secondary=secondary;
    }
    public static MuPdfSession open(File path, File accelerator, boolean reflowable,
                                    int width, int height, int fontSize, String password, String css) throws IOException {
        return openInternal(path,accelerator,reflowable,width,height,fontSize,password,css,false);
    }
    /** Only the active primary reader can own one temporary per-page context. */
    public MuPdfSession openTemporaryPage(File path,File accelerator,int width,int height,int fontSize)throws IOException{
        synchronized(NATIVE_LOCK){
            valid();
            if(this!=primary||secondary||pageSecondary!=null)throw new IOException("Temporary page context is not available");
            return openInternal(path,accelerator,true,width,height,fontSize,"","",true);
        }
    }
    private static MuPdfSession openInternal(File path,File accelerator,boolean reflowable,int width,int height,int fontSize,String password,String css,boolean secondary)throws IOException{
        synchronized(NATIVE_LOCK) {
            if(!secondary&&primary!=null||secondary&&(primary==null||pageSecondary!=null))
                throw new IOException("A Librera session is already open");
            if (!path.isFile() || path.length()==0) throw new IOException("Empty document");
            long handle=0;
            try {
                // Same upstream JNI entrypoint and parameters as MuPdfDocument.openFile.
                if (!"1.28.5".equals(MuPdfDocument.getFzVersion())) throw new IOException("Unexpected Librera native version");
                handle=MuPdfDocument.open(64*1024*1024,0,path.getPath(),password==null?"":password,
                    css==null?"":css,1,1f,8,accelerator.getPath(),0);
                if(handle<=0)throw new IOException("Cannot open document");
                MuPdfSession session=new MuPdfSession(handle,accelerator,reflowable,secondary);
                session.layout(width,height,fontSize);
                if(secondary)pageSecondary=session;else primary=session;
                return session;
            } catch(Throwable failure) {
                if(handle>0)MuPdfDocument.free(handle);
                accelerator.delete();
                if(failure instanceof IOException)throw (IOException)failure;
                throw new IOException("Cannot open Librera document",failure);
            }
        }
    }
    public int layout(int width,int height,int fontSize) throws IOException {
        synchronized(NATIVE_LOCK) {
            valid();
            if(width<=0||height<=0||fontSize<=0)throw new IOException("Invalid layout size");
            int count=MuPdfDocument.getPageCount(document,width,height,fontSize);
            if(count<=0)throw new IOException("Cannot lay out document");
            pageCount=count;return count;
        }
    }
    public int pageCount(){synchronized(NATIVE_LOCK){return pageCount;}}
    public boolean isReflowable(){return reflowable;}
    private void valid() throws IOException {if(document<=0)throw new IOException("Closed document");}
    private long openPage(int index) throws IOException {
        valid();if(index<0||index>=pageCount)throw new IOException("Page number out of range");
        long page=MuPdfPage.open(document,index+1);
        if(page<=0)throw new IOException("Cannot open page");
        return page;
    }
    public RectF bounds(int index) throws IOException {
        synchronized(NATIVE_LOCK){long page=openPage(index);try{float[] v=new float[4];MuPdfPage.getBounds(document,page,v);RectF result=new RectF(v[0],v[1],v[2],v[3]);if(result.width()<=0||result.height()<=0)throw new IOException("Empty page bounds");return result;}finally{MuPdfPage.free(document,page);}}
    }
    /** Render bounded tile; the six-value affine matrix is the actual Librera JNI contract. */
    public Bitmap render(int index,int width,int height,float[] matrix) throws IOException {
        if(width<=0||height<=0||(long)width*height>8_000_000L||matrix.length!=6)throw new IOException("Invalid render tile");
        synchronized(NATIVE_LOCK){long page=openPage(index);try{
            int[] pixels=new int[width*height];
            MuPdfPage.renderPage(document,page,new int[]{0,0,width,height},matrix,pixels,-1,-1,-1);
            return Bitmap.createBitmap(pixels,width,height,Bitmap.Config.ARGB_8888);
        }finally{MuPdfPage.free(document,page);}}
    }
    public String text(int index) throws IOException {
        synchronized(NATIVE_LOCK){long page=openPage(index);try{
            ArrayList<TextChar> chars=MuPdfPage.text116(document,page);if(chars==null)return "";
            StringBuilder text=new StringBuilder();for(TextChar ch:chars)if(ch!=null&&Character.isValidCodePoint(ch.c))text.appendCodePoint(ch.c);return text.toString();
        }finally{MuPdfPage.free(document,page);}}
    }
    /** Upstream classic Librera PDF reflow: preserve image blocks in native HTML export. */
    public String pageHtmlWithImages(int index) throws IOException {
        synchronized(NATIVE_LOCK){long page=openPage(index);try{
            byte[] bytes=MuPdfPage.getPageAsHtml(document,page,4);
            if(bytes==null)throw new IOException("Unable to export PDF page");
            return new String(bytes,StandardCharsets.UTF_8);
        }finally{MuPdfPage.free(document,page);}}
    }
    /** Strict native export returns empty for a page containing unsupported vector paths. */
    public String strictPageHtml(int index)throws IOException{
        synchronized(NATIVE_LOCK){long page=openPage(index);try{
            byte[] bytes=MuPdfPage.getPageAsHtml(document,page,5);
            if(bytes==null)return "";
            return new String(bytes,StandardCharsets.UTF_8);
        }finally{MuPdfPage.free(document,page);}}
    }
    public int linkPage(String uri) throws IOException {
        synchronized(NATIVE_LOCK){valid();return MuPdfLinks.getLinkPage(document,uri);}
    }
    public List<Integer> findPages(String query) throws IOException {
        if(query==null||query.trim().isEmpty())return Collections.emptyList();
        String needle=query.toLowerCase(Locale.ROOT); List<Integer> matches=new ArrayList<>();
        for(int i=0,n=pageCount();i<n;i++){
            if(Thread.currentThread().isInterrupted())break;
            if(text(i).toLowerCase(Locale.ROOT).contains(needle))matches.add(i);
        }
        return matches;
    }
    public static final class OutlineEntry {
        public final String title;public final int page;public final int depth;
        OutlineEntry(String title,int page,int depth){this.title=title;this.page=page;this.depth=depth;}
    }
    public List<OutlineEntry> outline() throws IOException {
        synchronized(NATIVE_LOCK){valid();long root=MuPdfOutline.open(document);if(root<=0)return Collections.emptyList();
            List<OutlineEntry> entries=new ArrayList<>();try{walkOutline(root,0,entries,new java.util.HashSet<>());return entries;}finally{MuPdfOutline.free(document);}}
    }
    private void walkOutline(long node,int depth,List<OutlineEntry> out,java.util.Set<Long> visited) {
        if(depth>32)return;
        for(long link=node;link>0&&visited.size()<10000&&visited.add(link);link=MuPdfOutline.getNext(link)){
            byte[] title=MuPdfOutline.getTitleArray(document,link);String uri=MuPdfOutline.getLinkUri(link,document);
            int page=uri==null?-1:MuPdfLinks.getLinkPage(document,uri);
            if(title!=null&&page>=0&&page<pageCount)out.add(new OutlineEntry(new String(title,StandardCharsets.UTF_8),page,depth));
            walkOutline(MuPdfOutline.getChild(link),depth+1,out,visited);
        }
    }
    public String bookmarkText(int page) throws IOException {synchronized(NATIVE_LOCK){valid();return MuPdfDocument.getBookmarkTextInternal(document,page+1);}}
    public int findBookmarkPage(int page,String text,String pageText,int range)throws IOException{synchronized(NATIVE_LOCK){valid();return MuPdfDocument.findBookmarkPageInternal(document,page+1,text==null?"":text,pageText==null?"":pageText,range)-1;}}
    @Override public void close(){synchronized(NATIVE_LOCK){
        if(document>0){
            if(this==primary&&pageSecondary!=null){try{pageSecondary.close();}catch(Throwable ignored){}}
            try{MuPdfDocument.free(document);}finally{
                document=0;pageCount=0;
                if(this==primary)primary=null;if(this==pageSecondary)pageSecondary=null;
                accelerator.delete();
            }
        }
    }}
}
