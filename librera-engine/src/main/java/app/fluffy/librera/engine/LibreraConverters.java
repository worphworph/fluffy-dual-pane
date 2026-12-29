package app.fluffy.librera.engine;
import com.foobnix.ext.office.*;
import com.foobnix.sys.TempHolder;
import com.foobnix.libmobi.LibMobi;
import java.io.File;
import java.io.IOException;
import java.util.Locale;

/** Exact upstream office conversion entrypoints; only cancellation/logging supplied by host. */
public final class LibreraConverters {
    private LibreraConverters(){}
    public static File toEpub(File input,String extension,File target)throws IOException{
        TempHolder.get().loadingCancelled.set(false);
        String ext=extension.toLowerCase(Locale.ROOT);
        boolean ok=false;
        try{
            switch(ext){
                case "fb2":case "fbd": ok=com.foobnix.ext.Fb2Extractor.get().convert(input.getPath(),target.getPath(),false,null);if(!ok)ok=com.foobnix.ext.Fb2Extractor.get().convert(input.getPath(),target.getPath(),true,null);break;
                case "doc":ok=DocToEpub.convert(input.getPath(),target);break;
                case "docx":ok=DocxToEpub.convert(input.getPath(),target);break;
                case "odt":ok=OdtToEpub.convert(input.getPath(),target);break;
                case "rtf":ok=RtfToEpub.convert(input.getPath(),target);break;
                case "mobi":case "azw":case "azw3":case "azw4":case "prc":case "pdb":
                    // Same native conversion as upstream MobiExtract.extract.
                    System.loadLibrary("mobi");
                    String path=target.getPath();if(!path.endsWith(".epub"))throw new IOException("EPUB output required");
                    LibMobi.convertToEpub(input.getPath(),path.substring(0,path.length()-5));ok=target.isFile();break;
                default:throw new IOException("Converter not supported by this extraction stage");
            }
            if(!ok||!target.isFile()||target.length()==0||TempHolder.get().loadingCancelled.get())throw new IOException("Librera conversion failed or cancelled");
            return target;
        }catch(Throwable e){target.delete();if(e instanceof IOException)throw (IOException)e;throw new IOException("Librera conversion failed",e);}
    }
    public static void cancel(){TempHolder.get().loadingCancelled.set(true);}
}
