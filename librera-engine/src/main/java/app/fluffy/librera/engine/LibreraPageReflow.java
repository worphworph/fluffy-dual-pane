package app.fluffy.librera.engine;

// GPL-3.0-or-later. Uses the pinned classic Librera native structured-text/image
// exporter; exact upstream PDF line normalization and image extraction contract.
import android.text.Html;
import android.util.Base64;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.*;
import java.util.zip.*;

/** Current source page only. Reject incomplete/unsupported exports, never guess missing content. */
public final class LibreraPageReflow {
    private LibreraPageReflow(){}
    private static final String BEGIN="<image-begin>", END="<image-end>";
    private static final String LEDGER_BEGIN="<graphic-text-begin>", LEDGER_END="<graphic-text-end>";
    private static final String BACKGROUND_BEGIN="<page-background>", BACKGROUND_END="</page-background>";
    private static final long LIMIT=32L*1024*1024;
    private static String comparable(String value){
        String s=Normalizer.normalize(value,Normalizer.Form.NFKC);
        StringBuilder out=new StringBuilder();
        for(int i=0;i<s.length();){int cp=s.codePointAt(i);i+=Character.charCount(cp);
            if(!Character.isWhitespace(cp)&&!Character.isSpaceChar(cp)&&cp!=0x00ad&&cp!=0xfffc)out.appendCodePoint(cp);
        }
        return out.toString();
    }
    private static void entry(ZipOutputStream zip,String path,byte[] data,boolean stored)throws IOException{
        ZipEntry e=new ZipEntry(path);
        if(stored){CRC32 crc=new CRC32();crc.update(data);e.setMethod(ZipEntry.STORED);e.setSize(data.length);e.setCompressedSize(data.length);e.setCrc(crc.getValue());}
        zip.putNextEntry(e);zip.write(data);zip.closeEntry();
    }
    private static void text(ZipOutputStream zip,String path,String data)throws IOException{
        entry(zip,path,data.getBytes(StandardCharsets.UTF_8),false);
    }
    /** True only when native strict exporter captured actual selectable text and all supported images. */
    public static boolean convert(MuPdfSession source,int page,File target,LibreraPdfReflow.Cancellation cancel)throws IOException{
        cancel.check();
        String original=source.text(page);
        if(!LibreraPdfReflow.hasText(original))return false;
        String html=LibreraPdfReflow.normalizePage(source.strictPageHtml(page));
        if(html.isEmpty()||html.length()>LIMIT)return false;
        String background=null;
        if(html.startsWith(BACKGROUND_BEGIN)){
            int end=html.indexOf(BACKGROUND_END);if(end<0)return false;
            background=html.substring(BACKGROUND_BEGIN.length(),end);
            if(!background.matches("[0-9a-fA-F]{6}"))return false;
            html=html.substring(end+BACKGROUND_END.length());
        }
        if(html.contains(BACKGROUND_BEGIN)||html.contains(BACKGROUND_END))return false;
        // Keep the exact rendered graphic PNG bytes. The native ledger contains
        // the complete text of labels rasterized inside those graphic regions.
        List<byte[]> images=new ArrayList<>();
        List<String> imagePaths=new ArrayList<>(),mimes=new ArrayList<>();
        int off;long total=html.length();
        while((off=html.indexOf(BEGIN))>=0){
            cancel.check();
            int end=html.indexOf(END,off+BEGIN.length());if(end<0)return false;
            String data=html.substring(off+BEGIN.length(),end);
            String prefix,mime,extension;
            if(data.startsWith("data:image/jpeg;base64,")){prefix="data:image/jpeg;base64,";mime="image/jpeg";extension=".jpg";}
            else if(data.startsWith("data:image/png;base64,")){prefix="data:image/png;base64,";mime="image/png";extension=".png";}
            else return false;
            byte[] decoded;
            try{decoded=Base64.decode(data.substring(prefix.length()),Base64.DEFAULT);}
            catch(IllegalArgumentException invalid){return false;}
            total+=decoded.length;if(decoded.length==0||total>LIMIT)return false;
            String path="image-"+images.size()+extension;
            images.add(decoded);imagePaths.add(path);mimes.add(mime);
            html=html.substring(0,off)+LibreraPdfReflow.imageTag(path)+html.substring(end+END.length());
        }
        // Compare ALL source text, including labels now rendered inside figures,
        // in original block order. Drop the label ledger only AFTER exact comparison.
        if(!comparable(original).equals(comparable(Html.fromHtml(html,Html.FROM_HTML_MODE_LEGACY).toString())))return false;
        int ledgerStart;
        while((ledgerStart=html.indexOf(LEDGER_BEGIN))>=0){
            cancel.check();
            int end=html.indexOf(LEDGER_END,ledgerStart+LEDGER_BEGIN.length());
            if(end<0||images.isEmpty())return false;
            String label=html.substring(ledgerStart+LEDGER_BEGIN.length(),end);
            if(label.contains(LEDGER_BEGIN)||label.contains("<img"))return false;
            html=html.substring(0,ledgerStart)+html.substring(end+LEDGER_END.length());
        }
        if(html.contains(LEDGER_END)||!LibreraPdfReflow.hasText(Html.fromHtml(html,Html.FROM_HTML_MODE_LEGACY).toString()))return false;
        cancel.check();
        try(ZipOutputStream zip=new ZipOutputStream(new BufferedOutputStream(new FileOutputStream(target),65536))){
            entry(zip,"mimetype","application/epub+zip".getBytes(StandardCharsets.US_ASCII),true);
            text(zip,"META-INF/container.xml","<?xml version=\"1.0\"?><container version=\"1.0\" xmlns=\"urn:oasis:names:tc:opendocument:xmlns:container\"><rootfiles><rootfile full-path=\"OEBPS/content.opf\" media-type=\"application/oebps-package+xml\"/></rootfiles></container>");
            StringBuilder manifest=new StringBuilder("<item id=\"p\" href=\"page.xhtml\" media-type=\"application/xhtml+xml\"/>");
            for(int i=0;i<images.size();i++){
                cancel.check();
                entry(zip,"OEBPS/"+imagePaths.get(i),images.get(i),false);
                manifest.append("<item id=\"im").append(i).append("\" href=\"").append(imagePaths.get(i)).append("\" media-type=\"").append(mimes.get(i)).append("\"/>");
            }
            String xhtml=LibreraPdfReflow.pageXhtml(html);
            if(background!=null)xhtml=xhtml.replace("<body>","<body style=\"background-color:#"+background+";\">");
            text(zip,"OEBPS/page.xhtml",xhtml);
            text(zip,"OEBPS/content.opf","<?xml version=\"1.0\" encoding=\"UTF-8\"?><package version=\"2.0\" unique-identifier=\"uid\" xmlns=\"http://www.idpf.org/2007/opf\"><metadata xmlns:dc=\"http://purl.org/dc/elements/1.1/\"><dc:identifier id=\"uid\">urn:uuid:"+UUID.randomUUID()+"</dc:identifier><dc:title>Page</dc:title><dc:language>und</dc:language></metadata><manifest>"+manifest+"</manifest><spine><itemref idref=\"p\"/></spine></package>");
            cancel.check();zip.finish();return true;
        }catch(OutOfMemoryError oom){target.delete();throw new IOException("Page wrap memory limit",oom);}
        catch(IOException|RuntimeException e){target.delete();throw e;}
    }
}
