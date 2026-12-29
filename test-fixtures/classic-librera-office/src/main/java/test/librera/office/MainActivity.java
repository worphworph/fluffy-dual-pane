package test.librera.office;
import android.app.Activity;
import android.os.Bundle;
import android.util.Log;
import android.widget.TextView;
import com.foobnix.ext.office.*;
import com.foobnix.sys.TempHolder;
import java.io.*;
import java.nio.file.*;
import java.util.zip.*;
import org.xmlpull.v1.XmlPullParser;
import com.foobnix.ext.XmlParser;
public final class MainActivity extends Activity {
 @Override public void onCreate(Bundle b){
  super.onCreate(b);TextView view=new TextView(this);view.setText("Testing actual Librera converters");setContentView(view);
  new Thread(()->{
   try {
    for(String ext:new String[]{"doc","docx","odt","rtf"}) {
      File input=new File(getCacheDir(),"test."+ext), output=new File(getCacheDir(),ext+".epub");
      try(var in=getAssets().open("test."+ext)){Files.copy(in,input.toPath(),StandardCopyOption.REPLACE_EXISTING);}
      TempHolder.get().loadingCancelled.set(false);
      boolean ok=switch(ext){case "doc"->DocToEpub.convert(input.getPath(),output);case "docx"->DocxToEpub.convert(input.getPath(),output);case "odt"->OdtToEpub.convert(input.getPath(),output);default->RtfToEpub.convert(input.getPath(),output);};
      if(!ok||!output.isFile())throw new IOException("converter failed "+ext);
      int chapters=0,textLength=0;
      try(ZipFile z=new ZipFile(output)){
       for(String key:new String[]{"mimetype","META-INF/container.xml","OEBPS/content.opf","OEBPS/toc.ncx"})if(z.getEntry(key)==null)throw new IOException("missing epub "+key);
       var en=z.entries();while(en.hasMoreElements()){var e=en.nextElement();if(!e.getName().matches("OEBPS/chapter[0-9]+\\.xhtml"))continue;
        chapters++;try(var in=z.getInputStream(e)){XmlPullParser p=XmlParser.buildPullParser();p.setInput(in,"UTF-8");for(int t=p.getEventType();t!=XmlPullParser.END_DOCUMENT;t=p.next())if(t==XmlPullParser.TEXT)textLength+=p.getText().trim().length();}
       }
      }
      if(chapters<1||textLength<1)throw new IOException("no chapter text "+ext);
      Log.i("OfficeSmoke","OFFICE_PASS "+ext+" chapters="+chapters+" textLength="+textLength+" bytes="+output.length());
    }
    Log.i("OfficeSmoke","OFFICE_ALL_PASS");runOnUiThread(()->view.setText("Office converter tests passed"));
   }catch(Throwable e){Log.e("OfficeSmoke","SMOKE_FAIL",e);}
  },"isolated-office-test").start();
 }
}
