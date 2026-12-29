package test.librera.smoke;
import android.app.Activity;
import android.os.Bundle;
import android.graphics.Bitmap;
import android.widget.ImageView;
import android.util.Log;
import android.view.KeyEvent;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import org.ebookdroid.droids.mupdf.codec.*;
public final class MainActivity extends Activity {
  ImageView view;
  int mode=0;
  Bitmap bitmap;
  void check(boolean pass,String what) {if (!pass) throw new IllegalStateException(what);}
  @Override public void onCreate(Bundle b) {
    super.onCreate(b);
    view=new ImageView(this);view.setScaleType(ImageView.ScaleType.FIT_CENTER);setContentView(view);
    try {
      String nativeVersion=MuPdfDocument.getFzVersion();
      Log.i("LibreraSmoke","NATIVE_VERSION="+nativeVersion);
      check(nativeVersion.equals("1.28.5"),"wrong JNI version");
      render("neutral.pdf",1,"RED",false);
    } catch(Throwable e) {Log.e("LibreraSmoke","SMOKE_FAIL",e);}
  }
  void render(String asset,int index,String marker,boolean toc) throws Exception {
    File f=new File(getCacheDir(),asset);
    try (var in=getAssets().open(asset)) {Files.copy(in,f.toPath(),java.nio.file.StandardCopyOption.REPLACE_EXISTING);}
    long d=MuPdfDocument.open(64*1024*1024,0,f.getPath(),"","",1,1f,8,f.getPath()+".accel",0);
    check(d>0,"document handle");
    long p=0;
    try {
      int count=MuPdfDocument.getPageCount(d,800,600,24);check(count>=index,"page count");
      p=MuPdfPage.open(d,index);check(p>0,"page handle");
      float[] bounds=new float[4];MuPdfPage.getBounds(d,p,bounds);
      float w=bounds[2]-bounds[0],h=bounds[3]-bounds[1];check(w>0&&h>0,"bounds");
      int[] pixels=new int[800*600];
      float[] matrix={800/w,0,0,600/h,-bounds[0]*800/w,-bounds[1]*600/h};
      MuPdfPage.renderPage(d,p,new int[]{0,0,800,600},matrix,pixels,-1,-1,-1);
      int colored=0,nonwhite=0;
      for(int v:pixels){int red=(v>>>16)&255,green=(v>>>8)&255,blue=v&255;
        if(red<235||green<235||blue<235)nonwhite++;
        if(marker.equals("RED")? red>175&&green<110&&blue<110 : blue>175&&red<110&&green<110) colored++;
      }
      check(nonwhite>200,"blank page");if(!toc)check(colored>10000,"missing expected PDF color");
      StringBuilder text=new StringBuilder();java.util.ArrayList<TextChar> chars=MuPdfPage.text116(d,p);
      check(chars!=null,"text blocks");
      for(TextChar ch:chars)if(ch!=null && Character.isValidCodePoint(ch.c))text.appendCodePoint(ch.c);
      check(text.toString().contains(marker),"missing expected text: "+marker);
      if(toc){
        long out=MuPdfOutline.open(d);check(out>0,"outline");
        try {byte[] title=MuPdfOutline.getTitleArray(d,out);check(title!=null&&new String(title,StandardCharsets.UTF_8).contains("Neutral"),"outline title");}
        finally {MuPdfOutline.free(d);}
      }
      Bitmap next=Bitmap.createBitmap(pixels,800,600,Bitmap.Config.ARGB_8888);
      view.setImageBitmap(next);if(bitmap!=null)bitmap.recycle();bitmap=next;
      Log.i("LibreraSmoke","SMOKE_PASS "+asset+" page="+index+" count="+count+" text="+marker+" outline="+toc+" colored="+colored+" nonwhite="+nonwhite);
    } finally {if(p>0)MuPdfPage.free(d,p);MuPdfDocument.free(d);}
  }
  @Override public boolean onKeyDown(int k,KeyEvent event){
    if(k==KeyEvent.KEYCODE_DPAD_DOWN||k==KeyEvent.KEYCODE_DPAD_UP){
      if(event.getRepeatCount()!=0)return true;
      try {
        mode=(mode+1)%3;
        if(mode==0)render("neutral.pdf",1,"RED",false);
        if(mode==1)render("neutral.pdf",2,"BLUE",false);
        if(mode==2)render("neutral.epub",1,"RED",true);
      } catch(Throwable e){Log.e("LibreraSmoke","SMOKE_FAIL",e);}
      return true;
    }
    return super.onKeyDown(k,event);
  }
}
