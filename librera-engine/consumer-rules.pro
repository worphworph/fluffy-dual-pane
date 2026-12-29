# JNI uses fully qualified names and fields; preserve only exact Librera bridge owners.
-keep class org.ebookdroid.droids.mupdf.codec.** { *; }
-keep class org.ebookdroid.droids.djvu.codec.** { *; }
-keep class com.foobnix.ext.NativeArchive { *; }
-keep class com.foobnix.libmobi.LibMobi { *; }
-keep class org.ebookdroid.core.codec.PageTextBox { *; }
-keep class com.foobnix.ext.NativeTiff** { *; }
-keep class org.ebookdroid.core.codec.CodecPageInfo { *; }
