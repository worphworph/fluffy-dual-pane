package test.librera.formats;
import android.app.Activity;
import android.os.Bundle;
import android.util.Log;
import android.widget.TextView;
import android.graphics.BitmapFactory;
import java.io.*;
import java.nio.file.*;
import java.util.zip.*;
import com.foobnix.ext.NativeArchive;
import com.foobnix.libmobi.LibMobi;
import org.ebookdroid.droids.djvu.codec.*;
public final class MainActivity extends Activity {
 File asset(String n)throws Exception{File out=new File(getCacheDir(),n);try(var in=getAssets().open(n)){Files.copy(in,out.toPath(),StandardCopyOption.REPLACE_EXISTING);}return out;}
 void check(boolean yes,String why)throws Exception{if(!yes)throw new IOException(why);}
 @Override public void onCreate(Bundle b){super.onCreate(b);TextView v=new TextView(this);v.setText("Classic Librera native codecs");setContentView(v);
 new Thread(()->{try{
 for(String ext:new String[]{"cbz","cbr"}){
   NativeArchive archive=NativeArchive.open(asset("neutral."+ext).getPath()); check(archive!=null,"archive open "+ext);
   try{check(archive.getNames().size()==2,"entry count");
   for(int i=0;i<2;i++){byte[] data=archive.read(i);check(data!=null,"archive read");var bitmap=BitmapFactory.decodeByteArray(data,0,data.length);check(bitmap!=null,"image decode");int color=bitmap.getPixel(32,32);check(i==0?(color&0xffffff)==0xff0000:(color&0xffffff)==0x0000ff,"archive pixel");bitmap.recycle();}
   }finally{archive.close();}
   Log.i("FormatSmoke","FORMAT_PASS "+ext+" two decoded pages");
 }
 System.loadLibrary("mobi");
 for(String n:new String[]{"sample-cp1252","sample-ncx","sample-unicode-uncompressed"}){
   File input=asset(n+".mobi"),out=new File(getCacheDir(),n);
   int ret=LibMobi.convertToEpub(input.getPath(),out.getPath());
   File epub=new File(out.getPath()+".epub");check(epub.isFile(),"mobi conversion "+n+" code "+ret);
   try(ZipFile z=new ZipFile(epub)){check(z.getEntry("mimetype")!=null&&z.getEntry("META-INF/container.xml")!=null,"mobi epub structure");}
   Log.i("FormatSmoke","FORMAT_PASS "+n+" epub bytes="+epub.length());
 }
 System.loadLibrary("djvu");
 long c=DjvuContext.create(),doc=0,page=0;check(c!=0,"djvu context");
 try{doc=DjvuDocument.open(c,asset("neutral.djvu").getPath());check(doc!=0,"djvu document");check(DjvuDocument.getPageCount(doc)==1,"djvu count");
 page=DjvuDocument.getPage(doc,0);check(page!=0,"djvu page");check(DjvuPage.getWidth(page)>0&&DjvuPage.getHeight(page)>0,"djvu bounds");
 int[] px=new int[128*128];check(DjvuPage.renderPage(page,c,128,128,0,0,1,1,px,0),"djvu render");
 int varied=0;for(int a:px)if(a!=px[0])varied++;check(varied>100,"djvu blank");
 Log.i("FormatSmoke","FORMAT_PASS djvu width="+DjvuPage.getWidth(page)+" height="+DjvuPage.getHeight(page)+" varied="+varied);
 }finally{if(page!=0)DjvuPage.free(page);if(doc!=0)DjvuDocument.free(doc);DjvuContext.free(c);}
 Log.i("FormatSmoke","FORMATS_ALL_PASS");runOnUiThread(()->v.setText("Native format tests passed"));
 }catch(Throwable e){Log.e("FormatSmoke","SMOKE_FAIL",e);}},"neutral-format-test").start();}
}
