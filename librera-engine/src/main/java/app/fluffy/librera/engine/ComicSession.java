package app.fluffy.librera.engine;

import android.graphics.*;
import com.foobnix.ext.NativeArchive;
import com.foobnix.ext.NativeTiff;
import java.io.File;
import java.io.IOException;
import java.util.*;

/**
 * Host adapter for actual Librera 10.3.1 ComicDocument/ComicPage.
 * Page discovery, natural ordering and progressive decoding copied from pinned upstream;
 * native archive reader is unchanged. Fluffy applies its own exact color modes to output.
 */
public final class ComicSession implements AutoCloseable {
    private static final List<String> IMAGES=Arrays.asList(".jpg",".jpeg",".png",".webp",".gif",".bmp",".jfif",".avif",".heic",".heif",".tif",".tiff");
    private final NativeArchive archive;
    private final List<Integer> pages;
    private boolean closed;
    private ComicSession(NativeArchive archive)throws IOException{
        this.archive=archive;pages=readPages(archive);if(pages.isEmpty()){archive.close();throw new IOException("Comic contains no readable images");}
    }
    public static ComicSession open(File file)throws IOException{
        NativeArchive archive=NativeArchive.open(file.getPath());
        if(archive==null)throw new IOException("Cannot open comic archive");
        return new ComicSession(archive);
    }
    private static List<Integer> readPages(final NativeArchive archive) {
        final List<String> names = archive.getNames();
        final List<Integer> pages = new ArrayList<Integer>();
        for (int i = 0; i < names.size(); i++) {
            // only a file has a name here
            if (isImage(names.get(i))) {
                pages.add(i);
            }
        }
        Collections.sort(pages, new Comparator<Integer>() {
            @Override
            public int compare(final Integer a, final Integer b) {
                return naturalCompare(names.get(a), names.get(b));
            }
        });
        return pages;
    }

    public static boolean isImage(final String name) {
        if (name == null) {
            return false;
        }
        final String lower = name.toLowerCase(Locale.US);
        // The resource forks a Mac puts in a zip are copies of the images, under the same names
        for (final String part : lower.split("/")) {
            if (part.startsWith("._") || "__macosx".equals(part)) {
                return false;
            }
        }
        for (final String ext : IMAGES) {
            if (lower.endsWith(ext)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Compares names the way a reader expects pages to follow one another: digits as numbers, so
     * {@code page9} comes before {@code page10}, which a plain string sort gets wrong and most
     * comics are numbered without leading zeros.
     */
    public static int naturalCompare(final String a, final String b) {
        int i = 0;
        int j = 0;
        while (i < a.length() && j < b.length()) {
            final char ca = a.charAt(i);
            final char cb = b.charAt(j);
            if (Character.isDigit(ca) && Character.isDigit(cb)) {
                // Compare the whole runs of digits as one number each, leading zeros ignored
                final int startA = i;
                final int startB = j;
                while (i < a.length() && Character.isDigit(a.charAt(i))) {
                    i++;
                }
                while (j < b.length() && Character.isDigit(b.charAt(j))) {
                    j++;
                }
                final String numA = trimZeros(a.substring(startA, i));
                final String numB = trimZeros(b.substring(startB, j));
                if (numA.length() != numB.length()) {
                    return numA.length() - numB.length();
                }
                final int diff = numA.compareTo(numB);
                if (diff != 0) {
                    return diff;
                }
            } else {
                final char la = Character.toLowerCase(ca);
                final char lb = Character.toLowerCase(cb);
                if (la != lb) {
                    return la - lb;
                }
                i++;
                j++;
            }
        }
        return (a.length() - i) - (b.length() - j);
    }

    private static String trimZeros(final String digits) {
        int k = 0;
        while (k < digits.length() - 1 && digits.charAt(k) == '0') {
            k++;
        }
        return digits.substring(k);
    }


    static int sampleSize(final int imageW, final int imageH, final int targetW, final int targetH) {
        int sample = 1;
        while (targetW > 0 && targetH > 0
                && imageW / (sample * 2) >= targetW
                && imageH / (sample * 2) >= targetH) {
            sample *= 2;
        }
        return sample;
    }


    public int pageCount(){return closed?0:pages.size();}
    private synchronized byte[] read(int index)throws IOException{
        if(closed||index<0||index>=pages.size())throw new IOException("Invalid comic page");
        int entry=pages.get(index);
        long size=archive.getSize(entry);
        if(size>64L*1024*1024)throw new IOException("Comic page too large for isolated reader");
        byte[] bytes=archive.read(entry);if(bytes==null)throw new IOException("Cannot read comic page");
        return bytes;
    }
    public RectF bounds(int index)throws IOException{
        return bounds(read(index));
    }
    private RectF bounds(byte[] bytes)throws IOException{
        if(NativeTiff.isTiff(bytes)){int[] size=NativeTiff.size(bytes);if(size!=null&&size[0]>0&&size[1]>0)return new RectF(0,0,size[0],size[1]);}
        else {BitmapFactory.Options o=new BitmapFactory.Options();o.inJustDecodeBounds=true;BitmapFactory.decodeByteArray(bytes,0,bytes.length,o);if(o.outWidth>0&&o.outHeight>0)return new RectF(0,0,o.outWidth,o.outHeight);}
        throw new IOException("Cannot determine comic page bounds");
    }
    private Bitmap decode(byte[] bytes,int sample){
        if(NativeTiff.isTiff(bytes))return NativeTiff.decode(bytes,sample);
        BitmapFactory.Options options=new BitmapFactory.Options();options.inPreferredConfig=Bitmap.Config.ARGB_8888;options.inSampleSize=sample;return BitmapFactory.decodeByteArray(bytes,0,bytes.length,options);
    }
    public synchronized Bitmap render(int index,int width,int height,RectF slice)throws IOException{
        if(width<=0||height<=0||(long)width*height>8_000_000L||slice.width()<=0||slice.height()<=0)throw new IOException("Invalid comic tile");
        byte[] bytes=read(index);RectF info=bounds(bytes);
        int pageW=Math.max(1,Math.round(width/slice.width())),pageH=Math.max(1,Math.round(height/slice.height()));
        int sample=sampleSize((int)info.width(),(int)info.height(),pageW,pageH);
        Bitmap decoded=null;
        try{decoded=decode(bytes,sample);}catch(OutOfMemoryError ignored){}
        if(decoded==null)decoded=decode(bytes,sample*2);
        if(decoded==null)throw new IOException("Cannot decode comic page");
        Bitmap bitmap=null;
        try{
            bitmap=Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888);
            Rect src=new Rect(Math.round(slice.left*decoded.getWidth()),Math.round(slice.top*decoded.getHeight()),Math.round(slice.right*decoded.getWidth()),Math.round(slice.bottom*decoded.getHeight()));
            if(src.right<=src.left)src.right=Math.min(decoded.getWidth(),src.left+1);
            if(src.bottom<=src.top)src.bottom=Math.min(decoded.getHeight(),src.top+1);
            Paint paint=new Paint();paint.setFilterBitmap(true);paint.setAntiAlias(true);
            Canvas canvas=new Canvas(bitmap);canvas.drawColor(Color.WHITE);canvas.drawBitmap(decoded,src,new Rect(0,0,width,height),paint);
            return bitmap;
        }catch(Throwable e){if(bitmap!=null)bitmap.recycle();throw new IOException("Cannot render comic page",e);}finally{decoded.recycle();}
    }
    @Override public synchronized void close(){if(!closed){closed=true;archive.close();}}
}
