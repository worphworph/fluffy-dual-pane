package org.ebookdroid.droids.mupdf.codec;
/** Test-only declaration of exact upstream JNI signatures. */
public final class MuPdfPage {
  public static native long open(long dochandle,int pageno);
  public static native void getBounds(long dochandle,long handle,float[] bounds);
  public static native void renderPage(long dochandle,long pagehandle,int[] viewboxarray,float[] matrixarray,int[] bufferarray,int r,int g,int b);
  public static native java.util.ArrayList<TextChar> text116(long docHandle,long pageHandle);
  public static native void free(long dochandle,long handle);
}