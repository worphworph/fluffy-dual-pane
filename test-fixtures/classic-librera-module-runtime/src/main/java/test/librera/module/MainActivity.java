package test.librera.module;
import android.app.Activity;import android.os.Bundle;import android.os.Debug;import android.util.Log;
import android.widget.ImageView;import android.graphics.*;import java.nio.file.*;import java.io.*;import java.util.*;
import app.fluffy.librera.engine.*;
public final class MainActivity extends Activity{
 ImageView view;
 File asset(String n)throws Exception{File out=new File(getCacheDir(),n);try(var in=getAssets().open(n)){Files.copy(in,out.toPath(),StandardCopyOption.REPLACE_EXISTING);}return out;}
 void require(boolean p,String why)throws Exception{if(!p)throw new IOException(why);}
 int maps()throws Exception{int n=0;for(String l:Files.readAllLines(java.nio.file.Path.of("/proc/self/maps")))if(l.matches(".*lib(mupdf|archive|mobi|djvu|tiff)\\.so.*"))n++;return n;}
 void state(String tag)throws Exception{Log.i("ModuleSmoke","STATE "+tag+" nativeMaps="+maps()+" pssKiB="+Debug.getPss());}
 void show(Bitmap b){runOnUiThread(()->view.setImageBitmap(b));}
 int nonwhite(Bitmap b){int n=0;for(int y=0;y<b.getHeight();y+=2)for(int x=0;x<b.getWidth();x+=2){int c=b.getPixel(x,y)&0xffffff;if(((c>>16)&255)<235||((c>>8)&255)<235||(c&255)<235)n++;}return n;}
 void renderBook(File f,boolean reflow,String marker,boolean outline)throws Exception{
  File accel=new File(getCacheDir(),"test.accel");accel.delete();
  try(MuPdfSession session=MuPdfSession.open(f,accel,reflow,800,600,24,"","")){
    RectF b=session.bounds(0);float[] matrix={800/b.width(),0,0,600/b.height(),-b.left*800/b.width(),-b.top*600/b.height()};
    Bitmap bitmap=session.render(0,800,600,matrix);require(nonwhite(bitmap)>20,"blank "+f.getName());show(bitmap);
    if(marker!=null)require(session.text(0).contains(marker),"missing text "+f.getName());
    if(outline)require(!session.outline().isEmpty(),"empty resolved outline "+f.getName());
    if(f.getName().equals("neutral.xps")||f.getName().equals("neutral.oxps"))require((bitmap.getPixel(200,200)&0xffffff)==0xff0000,"XPS red paint at expected location");
    if(f.getName().equals("neutral.pdf")){require(session.pageCount()==2,"PDF count");Bitmap second=session.render(1,800,600,matrix);require((second.getPixel(200,350)&0xffffff)==0x0000ff,"PDF page2 blue");second.recycle();}
    Log.i("ModuleSmoke","MODULE_PASS "+f.getName()+" pages="+session.pageCount()+" nonwhite="+nonwhite(bitmap));
    state("reading");
  }
  state("closed");
 }
 @Override public void onCreate(Bundle b){super.onCreate(b);view=new ImageView(this);view.setScaleType(ImageView.ScaleType.FIT_CENTER);setContentView(view);
 new Thread(()->{try{
 state("coldOff");require(maps()==0,"native loaded before open");
 for(String n:new String[]{"neutral.pdf","neutral.epub","neutral.fb2","neutral.fb2.zip","neutral.cbz","neutral.cbr","neutral.djvu","neutral.xps","test.doc","test.docx","test.odt","test.rtf"})require(LibreraFormat.ofName(n)!=null,"missing format "+n);
 state("coldOn");require(maps()==0,"native loaded by format routing");
 renderBook(asset("neutral.pdf"),false,"RED",false);
 renderBook(asset("neutral.epub"),true,"RED",true);
 for(String n:new String[]{"neutral.fb2","neutral.fb2.zip","test.doc","test.docx","test.odt","test.rtf","sample-cp1252.mobi","sample-ncx.mobi","sample-unicode-uncompressed.mobi"}){
   File workspace=new File(getCacheDir(),"convert-"+n);require(workspace.mkdirs()||workspace.isDirectory(),"converter workspace");File target=new File(workspace,"converted.epub");File converted=LibreraConverters.toEpub(asset(n),LibreraFormat.extension(n),target);renderBook(converted,true,n.startsWith("neutral.fb2")?"NEUTRAL":null,false);
 }
 for(String n:new String[]{"neutral.cbz","neutral.cbr"}){
  try(ComicSession session=ComicSession.open(asset(n))){require(session.pageCount()==2,"comic count");for(int i=0;i<2;i++){Bitmap img=session.render(i,64,64,new RectF(0,0,1,1));require((img.getPixel(32,32)&0xffffff)==(i==0?0xff0000:0x0000ff),"comic pixel");img.recycle();}Log.i("ModuleSmoke","MODULE_PASS "+n+" two pages");}
 }
 try(DjvuSession djvu=DjvuSession.open(asset("neutral.djvu"))){require(djvu.pageCount()==1,"djvu count");RectF dim=djvu.bounds(0);require(dim.width()>0&&dim.height()>0,"djvu dimensions");Bitmap bitmap=djvu.render(0,128,128,new RectF(0,0,1,1));require(nonwhite(bitmap)>20,"djvu blank");show(bitmap);Log.i("ModuleSmoke","MODULE_PASS djvu "+dim.width()+"x"+dim.height());}
 renderBook(asset("neutral.xps"),false,null,false);
 renderBook(asset("neutral.oxps"),false,null,false);
 renderBook(asset("neutral.txt"),true,"NEUTRAL",false);
 renderBook(asset("neutral.html"),true,"NEUTRAL",false);
 renderBook(asset("neutral.htm"),true,"NEUTRAL",false);
 renderBook(asset("neutral.xhtml"),true,"NEUTRAL",false);
 for(String n:new String[]{"neutral.fbd","neutral.fbz","neutral.azw","neutral.azw3","neutral.azw4","neutral.pdb","neutral.prc"}){
  File ws=new File(getCacheDir(),"alias-"+n);require(ws.mkdirs()||ws.isDirectory(),"alias workspace");File converted=LibreraConverters.toEpub(asset(n),LibreraFormat.extension(n),new File(ws,"converted.epub"));renderBook(converted,true,n.endsWith(".fbd")||n.endsWith(".fbz")?"NEUTRAL":null,false);Log.i("ModuleSmoke","ALIAS_PASS "+n);
 }
 try(DjvuSession djvu=DjvuSession.open(asset("neutral.djv"))){RectF dim=djvu.bounds(0);require(dim.width()>0&&dim.height()>0,"DJV dimensions");Bitmap bmp=djvu.render(0,128,128,new RectF(0,0,1,1));require(nonwhite(bmp)>20,"DJV blank");bmp.recycle();Log.i("ModuleSmoke","ALIAS_PASS neutral.djv");}
 for(String n:new String[]{"a.pdf","a.epub","a.fb2","a.fbd","a.fb2.zip","a.fbz","a.mobi","a.azw","a.azw3","a.azw4","a.pdb","a.prc","a.doc","a.docx","a.odt","a.rtf","a.cbz","a.cbr","a.djvu","a.djv","a.xps","a.oxps","a.txt","a.html","a.htm","a.xhtml"})require(LibreraFormat.ofName(n)!=null,"unrecognized alias "+n);
 Log.i("ModuleSmoke","ALL_26_EXTENSIONS_RECOGNIZED");
 boolean genuineFailure=false;
 for(String n:new String[]{"genuine-kf8.azw3","genuine-palmdoc.pdb","genuine-palmdoc.prc","genuine-print-replica.azw4"}){
   try{File ws=new File(getCacheDir(),"genuine-"+n);require(ws.mkdirs()||ws.isDirectory(),"genuine workspace");
     File converted=LibreraConverters.toEpub(asset(n),LibreraFormat.extension(n),new File(ws,"converted.epub"));
     if(n.endsWith(".azw4")){
       // Ensure the conversion actually transported the embedded original PDF, not a blank XHTML placeholder.
       byte[] expected=Files.readAllBytes(asset("neutral.pdf").toPath());
       boolean pdfFound=false;try(java.util.zip.ZipFile zip=new java.util.zip.ZipFile(converted)){
         var es=zip.entries();while(es.hasMoreElements()){var e=es.nextElement();if(e.getName().toLowerCase(java.util.Locale.ROOT).endsWith(".pdf"))try(var in=zip.getInputStream(e)){if(java.util.Arrays.equals(in.readAllBytes(),expected))pdfFound=true;}}
       }require(pdfFound,"Print Replica converted archive lacks original PDF");
       // Same reflow route as actual Fluffy; successful paint is mandatory.
       renderBook(converted,true,null,false);
     }else renderBook(converted,true,null,false);
     Log.i("ModuleSmoke","GENUINE_PASS "+n);
   }catch(Throwable ex){genuineFailure=true;Log.e("ModuleSmoke","GENUINE_FAIL "+n,ex);}
 }
 require(!genuineFailure,"one or more genuine variants failed");
 state("allClosed");Log.i("ModuleSmoke","MODULE_ALL_PASS");
 }catch(Throwable e){Log.e("ModuleSmoke","SMOKE_FAIL",e);}},"isolated-module-test").start();}
}
