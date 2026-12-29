package com.foobnix.pdf.info.model;
/** Host conversion defaults: no forced custom book style, hyphenation or BBCode. */
public final class BookCSS {
 public static final int STYLES_DOC_AND_USER=0,STYLES_ONLY_USER=2;
 private static final BookCSS INSTANCE=new BookCSS();
 public int documentStyle=STYLES_DOC_AND_USER;
 public boolean isAutoHypens=false,isEnableBBCode=false,isCapitalLetter=false;
 public static BookCSS get(){return INSTANCE;}
}