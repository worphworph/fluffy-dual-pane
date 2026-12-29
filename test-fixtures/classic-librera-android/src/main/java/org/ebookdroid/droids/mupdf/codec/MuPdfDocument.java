package org.ebookdroid.droids.mupdf.codec;
/** Test-only declaration of exact upstream JNI signatures; no reader implementation. */
public final class MuPdfDocument {
  static { System.loadLibrary("mupdf"); }
  public static native String getFzVersion();
  public static native long open(int storememory, int format, String fname, String pwd, String css, int useDocStyle, float scale, int antialias, String accel, int isImageScale);
  public static native int getPageCount(long handle,int w,int h,int size);
  public static native void free(long handle);
}