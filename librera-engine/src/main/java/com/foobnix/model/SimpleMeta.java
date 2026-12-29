package com.foobnix.model;
/** Converter host adapter: only text replacement data consumed by upstream HypenUtils.
 * Librera library/sync path mapping is deliberately not imported. */
public class SimpleMeta {
 public String name;
 public String path;
 public long time;
 public SimpleMeta(){}
 public SimpleMeta(String name,String path,long time){this.name=name;this.path=path;this.time=time;}
}
