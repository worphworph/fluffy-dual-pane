// Thin Fluffy host adapter declarations for actual Librera 10.3.1 JNI.
// Upstream: https://github.com/foobnix/LibreraReader/tree/8c3e2508f20bd06e0a47e565df29bcd1c023e6ca
// GPL-3.0-or-later; native MuPDF AGPL-3.0-or-later.
package org.ebookdroid.droids.mupdf.codec;
public final class MuPdfLinks { public static native int getLinkPage(long dochandle,String id); }