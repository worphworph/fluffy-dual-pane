package app.fluffy.librera.engine;
import android.graphics.Bitmap;
import android.graphics.RectF;
import org.ebookdroid.droids.djvu.codec.*;
import org.ebookdroid.core.codec.PageTextBox;
import java.io.File;
import java.io.IOException;
import java.util.*;
/** Host adapter for actual Librera DjVuLibre JNI. All native calls serialized, no services. */
public final class DjvuSession implements AutoCloseable {
 private long context,document;
 private int count;
 private DjvuSession(long c,long d,int n){context=c;document=d;count=n;}
 public static DjvuSession open(File input)throws IOException{
  long c=0,d=0;
  try{System.loadLibrary("djvu");c=DjvuContext.create();if(c==0)throw new IOException("Cannot initialize DjVu");
   d=DjvuDocument.open(c,input.getPath());if(d==0)throw new IOException("Cannot open DjVu");
   int n=DjvuDocument.getPageCount(d);if(n<=0)throw new IOException("Empty DjVu");
   return new DjvuSession(c,d,n);
  }catch(Throwable e){if(d!=0)DjvuDocument.free(d);if(c!=0)DjvuContext.free(c);throw new IOException("Cannot read DjVu",e);}
 }
 public synchronized int pageCount(){return count;}
 private long page(int index)throws IOException{if(document==0||index<0||index>=count)throw new IOException("Invalid DjVu page");long p=DjvuDocument.getPage(document,index);if(p==0)throw new IOException("Cannot open DjVu page");return p;}
 public synchronized RectF bounds(int index)throws IOException{if(document==0||index<0||index>=count)throw new IOException("Invalid DjVu page");org.ebookdroid.core.codec.CodecPageInfo info=new org.ebookdroid.core.codec.CodecPageInfo();int result=DjvuDocument.getPageInfo(document,index,context,info);if(result!=0||info.width<=0||info.height<=0)throw new IOException("Invalid DjVu dimensions");return new RectF(0,0,info.width,info.height);}
 public synchronized Bitmap render(int index,int width,int height,RectF slice)throws IOException{
  if(width<=0||height<=0||(long)width*height>8_000_000L||slice.width()<=0||slice.height()<=0)throw new IOException("Invalid DjVu tile");
  long p=page(index);try{int[] pixels=new int[width*height];if(!DjvuPage.renderPage(p,context,width,height,slice.left,slice.top,slice.width(),slice.height(),pixels,0))throw new IOException("DjVu render failure");return Bitmap.createBitmap(pixels,width,height,Bitmap.Config.ARGB_8888);}finally{DjvuPage.free(p);}
 }
 public synchronized List<PageTextBox> search(int index,String pattern)throws IOException{
  if(document==0||index<0||index>=count)throw new IOException("Invalid DjVu page");
  List<PageTextBox> result=DjvuPage.getPageText(document,index,context,pattern==null?null:pattern.toLowerCase(Locale.US));
  return result==null?Collections.emptyList():result;
 }
 public synchronized String text(int index)throws IOException{StringBuilder out=new StringBuilder();for(PageTextBox box:search(index,null))if(box!=null&&box.text!=null)out.append(box.text).append(' ');return out.toString();}
 public synchronized List<MuPdfSession.OutlineEntry> outline(){
  if(document==0)return Collections.emptyList();List<MuPdfSession.OutlineEntry> entries=new ArrayList<>();walk(DjvuOutline.open(document),0,entries,new HashSet<>());return entries;
 }
 private void walk(long expr,int depth,List<MuPdfSession.OutlineEntry> out,Set<Long> seen){
  if(depth>32)return;
  while(expr!=0&&seen.size()<10000&&seen.add(expr)&&DjvuOutline.expConsp(expr)){
   String title=DjvuOutline.getTitle(expr),link=DjvuOutline.getLink(expr,document);
   if(title!=null&&link!=null&&link.startsWith("#"))try{int p=Integer.parseInt(link.substring(1))-1;if(p>=0&&p<count)out.add(new MuPdfSession.OutlineEntry(title,p,depth));}catch(NumberFormatException ignored){}
   walk(DjvuOutline.getChild(expr),depth+1,out,seen);expr=DjvuOutline.getNext(expr);
  }
 }
 @Override public synchronized void close(){try{if(document!=0)DjvuDocument.free(document);}finally{document=0;count=0;if(context!=0)DjvuContext.free(context);context=0;}}
}
