package com.foobnix.sys;
/** Host cancellation adapter; actual upstream LoadingCancel source is retained. */
public final class TempHolder {
    private static final TempHolder INSTANCE=new TempHolder();
    public final LoadingCancel loadingCancelled=new LoadingCancel();
    public static TempHolder get(){return INSTANCE;}
}