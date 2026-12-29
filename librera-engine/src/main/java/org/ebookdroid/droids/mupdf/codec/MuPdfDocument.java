// Thin Fluffy host adapter declarations for actual Librera 10.3.1 JNI.
// Upstream: https://github.com/foobnix/LibreraReader/tree/8c3e2508f20bd06e0a47e565df29bcd1c023e6ca
// GPL-3.0-or-later; native MuPDF AGPL-3.0-or-later.
package org.ebookdroid.droids.mupdf.codec;
public final class MuPdfDocument {
 static {System.loadLibrary("mupdf");}
 public static native String getFzVersion();
 public static native long open(int storememory,int format,String fname,String pwd,String css,int useDocStyle,float scale,int antiAlias,String accel,int isImageScale);
 public static native int getPageCount(long handle,int w,int h,int size);
 public static native void free(long handle);
 public static native String getBookmarkTextInternal(long handle,int page);
 public static native int findBookmarkPageInternal(long handle,int page,String text,String pageText,int range);
}