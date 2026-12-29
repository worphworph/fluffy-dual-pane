package com.foobnix.model;
/** Host conversion defaults match pinned Librera. No library or application state. */
public final class AppState {
 private static final AppState INSTANCE=new AppState();
 public boolean isShowFooterNotesInText=false,isBionicMode=false,isEnableTextReplacement=false;
 public static AppState get(){return INSTANCE;}
}