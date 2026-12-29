// Thin Fluffy host adapter declarations for actual Librera 10.3.1 JNI.
// Upstream: https://github.com/foobnix/LibreraReader/tree/8c3e2508f20bd06e0a47e565df29bcd1c023e6ca
// GPL-3.0-or-later; native MuPDF AGPL-3.0-or-later.
package org.ebookdroid.droids.mupdf.codec;
public final class MuPdfPage {
 public static native long open(long dochandle,int pageno);
 public static native void getBounds(long dochandle,long handle,float[] bounds);
 public static native void renderPage(long dochandle,long pagehandle,int[] viewboxarray,float[] matrixarray,int[] bufferarray,int r,int g,int b);
 public static native java.util.ArrayList<TextChar> text116(long docHandle,long pageHandle);
 public static native byte[] getPageAsHtml(long docHandle,long pageHandle,int opts);
 public static native void free(long dochandle,long handle);
}