package com.foobnix.android.utils;
/** Reader host diagnostics without book paths, credentials or contents. */
public final class LOG {
    public static void d(Object msg,Object... rest){}
    public static void e(Throwable e,Object... rest){android.util.Log.w("LibreraEngine","Codec diagnostic "+e.getClass().getSimpleName());}
}