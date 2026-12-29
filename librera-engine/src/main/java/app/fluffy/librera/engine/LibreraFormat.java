package app.fluffy.librera.engine;

import java.util.Locale;
/** Pure routing metadata. Loading this class never loads a JNI library. */
public enum LibreraFormat {
 PDF(false,false),EPUB(true,false),FB2(true,true),FB2_ZIP(true,true),MOBI(true,true),
 OFFICE(true,true),COMIC(false,false),DJVU(false,false),XPS(false,false),TEXT(true,false),HTML(true,false);
 public final boolean reflowable,convert;
 LibreraFormat(boolean reflowable,boolean convert){this.reflowable=reflowable;this.convert=convert;}
 public static LibreraFormat ofName(String name){
  if(name==null)return null;String n=name.toLowerCase(Locale.ROOT);
  if(n.endsWith(".fb2.zip")||n.endsWith(".fbz"))return FB2_ZIP;
  int dot=n.lastIndexOf('.');if(dot<0)return null;
  switch(n.substring(dot+1)){
    case "pdf":return PDF;case "epub":return EPUB;case "fb2":case "fbd":return FB2;
    case "mobi":case "azw":case "azw3":case "azw4":case "pdb":case "prc":return MOBI;
    case "doc":case "docx":case "odt":case "rtf":return OFFICE;
    case "cbz":case "cbr":return COMIC;case "djvu":case "djv":return DJVU;
    case "xps":case "oxps":return XPS;case "txt":return TEXT;
    case "html":case "htm":case "xhtml":return HTML;default:return null;
  }
 }
 public static String extension(String name){String n=name.toLowerCase(Locale.ROOT);if(n.endsWith(".fb2.zip"))return "fb2.zip";int dot=n.lastIndexOf('.');return dot<0?"":n.substring(dot+1);}
}
