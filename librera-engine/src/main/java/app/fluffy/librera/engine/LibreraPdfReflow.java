package app.fluffy.librera.engine;

// GPL-3.0-or-later. Classic Librera 10.3.1, pinned 8c3e2508:
// ExtUtils.openPDFInTextReflowAsync, TxtUtils.replacePDFEndLine,
// Fb2Extractor.convertFolderToEpub; host adapts the ZIP to one XHTML per original page
// for bounded memory and unambiguous original-page navigation.
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.*;
import android.util.Base64;
import android.text.TextUtils;

/** Offline temporary PDF text reflow. No source writes, no network, no OCR. */
public final class LibreraPdfReflow {
    private LibreraPdfReflow(){}
    private static final String BEGIN="<image-begin>",END="<image-end>";
    private static final long STORAGE_LIMIT=128L*1024*1024;
    public interface Cancellation { void check() throws IOException; }

    public static boolean hasText(String text) {
        if(text==null)return false;
        int n=0;
        for(int i=0;i<text.length();){
            int cp=text.codePointAt(i);
            i+=Character.charCount(cp);
            if(Character.isLetterOrDigit(cp)&&++n>=5)return true;
        }
        return false;
    }

    public static String pageHref(int index){return "page-"+index+".xhtml";}
    private static String xml(String s){return TextUtils.htmlEncode(s==null?"":s);}
    private static void entry(ZipOutputStream zip,String name,byte[] bytes,boolean stored)throws IOException{
        ZipEntry e=new ZipEntry(name);
        if(stored){CRC32 crc=new CRC32();crc.update(bytes);e.setMethod(ZipEntry.STORED);e.setSize(bytes.length);e.setCompressedSize(bytes.length);e.setCrc(crc.getValue());}
        zip.putNextEntry(e);zip.write(bytes);zip.closeEntry();
    }
    private static void text(ZipOutputStream zip,String name,String value)throws IOException{
        entry(zip,name,value.getBytes(StandardCharsets.UTF_8),false);
    }
    public static String normalize(String html){
        return html.replace("-<end-line>","").replace("- <end-line>","")
                .replace("<end-line>"," ").replace("<pause>","").replace("<end-block>","");
    }
    // A style element inside generated EPUBs can become visible text in the
    // classic renderer. Keep image sizing on the image element, not in the document text.
    static String imageTag(String path){
        return "<img src=\""+path+"\" alt=\"\" style=\"max-width:100%;height:auto;\"/>";
    }
    static String pageXhtml(String html){
        return "<?xml version=\"1.0\" encoding=\"UTF-8\"?><html xmlns=\"http://www.w3.org/1999/xhtml\"><head><title></title></head><body>"+html+"</body></html>";
    }
    /** Preserve source punctuation for the strict source-page comparison. */
    static String normalizePage(String html){
        return html.replace("<end-line>"," ").replace("<pause>","").replace("<end-block>","");
    }
    /** Uses original classic native exporter and image data extraction; output is temporary. */
    public static void convert(MuPdfSession source,File target,Cancellation cancel)throws IOException{
        if(target.exists())throw new IOException("Reflow output already exists");
        long bytes=0;
        try(ZipOutputStream zip=new ZipOutputStream(new BufferedOutputStream(new FileOutputStream(target),65536))){
            entry(zip,"mimetype","application/epub+zip".getBytes(StandardCharsets.US_ASCII),true);
            text(zip,"META-INF/container.xml","<?xml version=\"1.0\" encoding=\"UTF-8\"?><container version=\"1.0\" xmlns=\"urn:oasis:names:tc:opendocument:xmlns:container\"><rootfiles><rootfile full-path=\"OEBPS/content.opf\" media-type=\"application/oebps-package+xml\"/></rootfiles></container>");
            StringBuilder manifest=new StringBuilder(),spine=new StringBuilder(),nav=new StringBuilder();
            List<MuPdfSession.OutlineEntry> outline=source.outline();
            int n=source.pageCount();
            if(n<=0||n>20000)throw new IOException("PDF reflow page limit");
            boolean anyText=false;
            for(int i=0;i<n;i++){
                cancel.check();
                anyText|=hasText(source.text(i));
                String html=normalize(source.pageHtmlWithImages(i));
                bytes+=html.length();
                if(bytes>STORAGE_LIMIT)throw new IOException("PDF reflow temporary storage limit");
                int image=0,begin;
                while((begin=html.indexOf(BEGIN))>=0){
                    cancel.check();
                    int end=html.indexOf(END,begin+BEGIN.length());
                    if(end<0)throw new IOException("Malformed upstream image block");
                    String data=html.substring(begin+BEGIN.length(),end);
                    String mime,extension,prefix;
                    if(data.startsWith("data:image/jpeg;base64,")){mime="image/jpeg";extension=".jpg";prefix="data:image/jpeg;base64,";}
                    else if(data.startsWith("data:image/png;base64,")){mime="image/png";extension=".png";prefix="data:image/png;base64,";}
                    else throw new IOException("Unsupported upstream image encoding");
                    byte[] decoded=Base64.decode(data.substring(prefix.length()),Base64.DEFAULT);
                    String path="image-"+i+"-"+(++image)+extension;
                    entry(zip,"OEBPS/"+path,decoded,false);
                    manifest.append("<item id=\"img-").append(i).append('-').append(image).append("\" href=\"").append(path).append("\" media-type=\"").append(mime).append("\"/>");
                    html=html.substring(0,begin)+imageTag(path)+html.substring(end+END.length());
                }
                String path=pageHref(i);
                text(zip,"OEBPS/"+path,pageXhtml(html));
                manifest.append("<item id=\"p").append(i).append("\" href=\"").append(path).append("\" media-type=\"application/xhtml+xml\"/>");
                spine.append("<itemref idref=\"p").append(i).append("\"/>");
            }
            if(!anyText)throw new IOException("No selectable PDF text");
            int order=0;
            for(MuPdfSession.OutlineEntry row:outline){
                if(row.page<0||row.page>=n)continue;
                order++;
                nav.append("<navPoint id=\"n").append(order).append("\" playOrder=\"").append(order).append("\"><navLabel><text>").append(xml(row.title)).append("</text></navLabel><content src=\"").append(pageHref(row.page)).append("\"/></navPoint>");
            }
            manifest.append("<item id=\"ncx\" href=\"toc.ncx\" media-type=\"application/x-dtbncx+xml\"/>");
            text(zip,"OEBPS/toc.ncx","<?xml version=\"1.0\" encoding=\"UTF-8\"?><ncx version=\"2005-1\" xmlns=\"http://www.daisy.org/z3986/2005/ncx/\"><head/><docTitle><text>PDF</text></docTitle><navMap>"+nav+"</navMap></ncx>");
            text(zip,"OEBPS/content.opf","<?xml version=\"1.0\" encoding=\"UTF-8\"?><package version=\"2.0\" unique-identifier=\"uid\" xmlns=\"http://www.idpf.org/2007/opf\"><metadata xmlns:dc=\"http://purl.org/dc/elements/1.1/\"><dc:identifier id=\"uid\">urn:uuid:"+UUID.randomUUID()+"</dc:identifier><dc:title>PDF</dc:title><dc:language>und</dc:language></metadata><manifest>"+manifest+"</manifest><spine toc=\"ncx\">"+spine+"</spine></package>");
            cancel.check();zip.finish();
        }catch(OutOfMemoryError oom){target.delete();throw new IOException("PDF reflow memory limit",oom);}
        catch(IOException|RuntimeException e){target.delete();throw e;}

    }
}
