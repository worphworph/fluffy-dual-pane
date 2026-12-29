package org.ebookdroid.droids.mupdf.codec;
public final class MuPdfOutline {
  public static native long open(long dochandle);
  public static native byte[] getTitleArray(long dochandle,long outlinehandle);
  public static native void free(long dochandle);
}