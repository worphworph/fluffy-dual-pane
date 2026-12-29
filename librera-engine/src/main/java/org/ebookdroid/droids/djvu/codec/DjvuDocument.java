// Host declarations matching actual upstream Librera 10.3.1 DjVu JNI; GPL-3.0-or-later.
package org.ebookdroid.droids.djvu.codec;
public final class DjvuDocument {public static native long open(long contextHandle,String fileName);public static native int getPageCount(long docHandle);public static native long getPage(long docHandle,int pageNumber);public static native void free(long docHandle);}