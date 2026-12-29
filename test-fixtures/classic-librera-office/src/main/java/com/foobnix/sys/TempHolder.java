package com.foobnix.sys;
/** Test host adapter for upstream converter cancellation; no application/UI references. */
public final class TempHolder {
 private static final TempHolder INSTANCE=new TempHolder();
 public final LoadingCancel loadingCancelled=new LoadingCancel();
 public static TempHolder get(){return INSTANCE;}
}