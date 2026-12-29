package com.foobnix.android.utils;
/** Test host adapter: no file names/content written to logs. */
public final class LOG {
 public static void d(Object msg,Object... rest){}
 public static void e(Throwable e,Object... rest){android.util.Log.w("OfficeSmoke","converter diagnostic "+e.getClass().getSimpleName());}
}