package com.foobnix.ext;

import android.graphics.Bitmap;
import android.text.TextUtils;
import android.util.Base64;

import com.foobnix.android.utils.LOG;
import com.foobnix.android.utils.TxtUtils;
import com.foobnix.hypen.HypenUtils;
import com.foobnix.model.AppData;
import com.foobnix.model.AppSP;
import com.foobnix.model.AppState;
import com.foobnix.model.SimpleMeta;
import com.foobnix.pdf.info.model.BookCSS;
import com.foobnix.sys.TempHolder;

import org.xmlpull.v1.XmlPullParser;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.ArrayDeque;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentSkipListMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.FutureTask;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/** Converter-only extraction from pinned Librera Fb2Extractor; app cover/library/download paths excluded. */
public class Fb2Extractor {
    public static final String FOOTER_NOTES_SIGN = "***";
    public static final String FOOTER_AFTRER_BOODY = "[!]";

    public static final String DIVIDER = "~@~";
    private static final int BUFFER_SIZE = 16 * 1024;
    public static String container_xml = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n" + //
            "<container version=\"1.0\" xmlns=\"urn:oasis:names:tc:opendocument:xmlns:container\">\n" + //
            "  <rootfiles>\n" + //
            "    <rootfile full-path=\"OEBPS/content.opf\" media-type=\"application/oebps-package+xml\"/>\n" + //
            "  </rootfiles>\n" + //
            "</container>";//
    public static String content_opf = "<?xml version=\"1.0\"?>\n" + //
            "<package version=\"2.0\" unique-identifier=\"uid\" xmlns=\"http://www.idpf.org/2007/opf\">\n" + //
            " <metadata xmlns:opf=\"http://www.idpf.org/2007/opf\" xmlns:dc=\"http://purl.org/dc/elements/1.1/\">\n" + //
            "  <dc:title>%title%</dc:title>\n" + //
            "  <dc:creator>%creator%</dc:creator>\n" + //
            "<meta name=\"cover\" content=\"cover.jpg\" />\n" + //
            " </metadata>\n" + //
            "\n" + "<manifest>\n" + //
            "  <item id=\"idBookFb2\" href=\"fb2.fb2\" media-type=\"application/xhtml+xml\"/>\n" + //
            "  <item id=\"idResourceFb2\" href=\"fb2.ncx\" media-type=\"application/x-dtbncx+xml\"/>\n" + //
            " </manifest>\n" + //
            " \n" + //
            "<spine toc=\"idResourceFb2\">\n" + //
            "  <itemref idref=\"idBookFb2\"/>\n" + //
            "</spine>\n" + //
            "</package>";//
    public static String NCX = "<?xml version=\"1.0\"?>\n" + //
            "<ncx version=\"2005-1\" xml:lang=\"en\" xmlns=\"http://www.daisy.org/z3986/2005/ncx/\">\n" + //
            " <head>\n" + //
            " </head>\n" + //
            " <docTitle>\n" + //
            "  <text>title</text>\n" + //
            " </docTitle>\n" + //
            " <navMap>" + //
            "%nav% \n" + //
            "   \n" + //
            " </navMap>\n" + //
            "</ncx>";//
    /**
     * The printed page numbers an EPUB 3 marks, by page, for the contents. Sorted, and written by
     * every thread an EPUB is converted on (EpubExtractor).
     */
    public static final Map<Integer, String> epub3Pages = new ConcurrentSkipListMap<>();
    static Fb2Extractor inst = new Fb2Extractor();
    static Pattern pattern = Pattern.compile("<a id=\"page(\\d+)\"");
    public Map<String, String> genresRus = new HashMap<>();

    private Fb2Extractor() {
    }

    public static Fb2Extractor get() {
        return inst;
    }

    public static String accurateLine(String line) {
        if (BookCSS.get().documentStyle == BookCSS.STYLES_ONLY_USER) {
            line = line.replace(TxtUtils.NON_BREAKE_SPACE, " ");
            line = line.replace(">" + TxtUtils.LONG_DASH1 + " ", ">" + TxtUtils.LONG_DASH1 + TxtUtils.NON_BREAKE_SPACE);
            line = line.replace(">" + TxtUtils.LONG_DASH2 + " ", ">" + TxtUtils.LONG_DASH2 + TxtUtils.NON_BREAKE_SPACE);
            //line = line.replace("_", "_" + HypenUtils.SHY); //break image paths
        }
        if (BookCSS.get().isEnableBBCode) {
            line = TxtUtils.convertBBCodeToHtml(line);
        }
        return line;
    }

    public static String includeFooterNotes(String line, Map<String, String> notes, String name) {
        if (notes == null || notes.isEmpty() || line.indexOf('[') < 0 && line.indexOf('{') < 0) {
            return line;
        }
        String suffix = "#" + name;
        int length = line.length();
        StringBuilder out = null;
        int copied = 0;
        // notes of a run like "[1][2]</a></sup>" go after the whole run
        StringBuilder pending = null;
        int pendingAt = 0;

        int i = 0;
        while (i < length) {
            char c = line.charAt(i);
            if (c == '<') {
                int close;
                if (line.startsWith("<!--", i)) {
                    close = line.indexOf("-->", i + 4);
                    close = close < 0 ? -1 : close + 2;
                } else {
                    close = line.indexOf('>', i + 1);
                }
                if (close < 0) {
                    break; // the tag goes on in the next line, the rest is not text
                }
                if (pending != null) {
                    if (line.startsWith("</", i)) {
                        pendingAt = close + 1;
                    } else {
                        out = appendNotes(out, line, copied, pendingAt, pending);
                        copied = pendingAt;
                        pending = null;
                    }
                }
                i = close + 1;
                continue;
            }
            if (c == '[' || c == '{') {
                int end = referenceEnd(line, i);
                if (end > 0) {
                    String value = notes.get(line.substring(i, end + 1) + suffix);
                    if (value != null) {
                        if (pending == null) {
                            pending = new StringBuilder();
                        }
                        pending.append(" <t>[")
                               .append(TxtUtils.escapeHtml(noteText(value, line.substring(i + 1, end))))
                               .append("]</t>");
                        pendingAt = end + 1;
                        i = end + 1;
                        continue;
                    }
                }
            }
            if (pending != null) {
                out = appendNotes(out, line, copied, pendingAt, pending);
                copied = pendingAt;
                pending = null;
            }
            i++;
        }
        if (pending != null) {
            out = appendNotes(out, line, copied, pendingAt, pending);
            copied = pendingAt;
        }
        if (out == null) {
            return line;
        }
        return out.append(line, copied, length).toString();
    }

    private static StringBuilder appendNotes(StringBuilder out, String line, int from, int to, CharSequence notes) {
        if (out == null) {
            out = new StringBuilder(line.length() + notes.length() + 16);
        }
        return out.append(line, from, to).append(notes);
    }

    // index of the bracket closing a reference like "[12]" or "{a}", at most 4 characters inside
    private static int referenceEnd(String line, int open) {
        int limit = Math.min(line.length(), open + 6);
        for (int j = open + 1; j < limit; j++) {
            char c = line.charAt(j);
            if (c == ']' || c == '}') {
                return j;
            }
            if (c == '[' || c == '{' || c == '<') {
                return -1;
            }
        }
        return -1;
    }

    // note text without its own number: "[12] text", "{12} text", "12. text", "12) text", "12 text"
    private static String noteText(String value, String label) {
        value = value.replace(TxtUtils.NON_BREAKE_SPACE, " ").trim();
        int close = label.length() + 1;
        for (int pass = 0; pass < 2; pass++) { // "[1] {1} text"
            if (value.length() > close && (value.charAt(0) == '[' || value.charAt(0) == '{')
                    && (value.charAt(close) == ']' || value.charAt(close) == '}') && value.startsWith(label, 1)) {
                value = value.substring(close + 1).trim();
            }
        }
        if (isDigits(label) && value.startsWith(label)) {
            int end = label.length();
            if (end < value.length() && (value.charAt(end) == '.' || value.charAt(end) == ')')) {
                end++;
            }
            if (end == value.length() || Character.isWhitespace(value.charAt(end))) {
                value = value.substring(end).trim();
            }
        }
        return value;
    }

    private static boolean isDigits(String text) {
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c < '0' || c > '9') {
                return false;
            }
        }
        return !text.isEmpty();
    }

    public static String genetateNCX(List<String> titles) {
        StringBuilder navs = new StringBuilder();
        for (int i = 0; i < titles.size(); i++) {
            navs.append(createNavPoint(i + 1, titles.get(i)));
        }
        return NCX.replace("%nav%", navs.toString());
    }

    public static List<String> getFb2Titles(String fb2, String encoding) throws Exception {
        XmlPullParser xpp = XmlParser.buildPullParser();

        final FileInputStream inputStream = new FileInputStream(fb2);
        xpp.setInput(inputStream, encoding);
        int eventType = xpp.getEventType();

        boolean isTitle = false;
        String title = "";
        List<String> titles = new ArrayList<String>();

        int section = 0;
        int dividerSection = -1;
        String dividerLine = null;
        boolean secondBody = false;
        while (eventType != XmlPullParser.END_DOCUMENT) {
            if (TempHolder.get().loadingCancelled.get()) {
                break;
            }
            if (eventType == XmlPullParser.START_TAG) {
                if (xpp.getName().equals("section")) {
                    section++;
                }
                if (xpp.getName().equals("title")) {
                    isTitle = true;
                }
                if (xpp.getName().equals("binary")) {
                    break;
                }

                if (xpp.getName().equals("body")) {
                    if (secondBody && xpp.getAttributeCount() > 0) {
                        break;
                    }
                    secondBody = true;
                }

            } else if (eventType == XmlPullParser.END_TAG) {
                if (xpp.getName().equals("title")) {
                    isTitle = false;
                    title = "[" + xpp.getName() + "]" + title;
                    titles.add(section + DIVIDER + title);
                    title = "";
                    if (section == dividerSection) {
                        titles.remove(dividerLine);
                    }
                }
                if (xpp.getName().equals("section")) {
                    section--;
                }

            } else if (eventType == XmlPullParser.TEXT) {
                if (isTitle) {
                    title = title + " " + xpp.getText().trim();
                }
            }
            eventType = xpp.next();
        }
        inputStream.close();
        if (!titles.isEmpty() && titles.get(titles.size() - 1).endsWith(DIVIDER)) {
            titles.remove(titles.size() - 1);
        }
        if (!titles.isEmpty() && titles.get(titles.size() - 1).endsWith(FOOTER_NOTES_SIGN)) {
            titles.remove(titles.size() - 1);
        }

        return titles;
    }

    public static String findHeaderEncoding(String fb2) {
        String encoding = "UTF-8";
        try {
            InputStream encodingCheck = new FileInputStream(fb2);
            byte[] header = new byte[80];
            encodingCheck.read(header);
            if (new String(header).toLowerCase(Locale.US).contains("windows-1251")) {
                encoding = "cp1251";
            } else if (new String(header).toLowerCase(Locale.US).contains("windows-1252")) {
                encoding = "cp1252";
            }
            encodingCheck.close();
            return encoding;
        } catch (Exception e) {
            return encoding;
        }
    }

    public static String createNavPoint(int id, String text) {
        return "\n\n<navPoint id=\"toc-" + id + "\" playOrder=\"" + id + "\">\n" + //
                "<navLabel>\n" + //
                "<text>" + TxtUtils.escapeHtml(text) + "</text>\n" + //
                "</navLabel>\n" + //
                "<content src=\"fb2.fb2#" + id + "\"/>\n" + //
                "</navPoint>"; //
    }

    public static String createNavPoint(int id, String text, String url) {
        return "\n\n<navPoint id=\"toc-" + id + "\" playOrder=\"" + id + "\">\n" + //
                "<navLabel>\n" + //
                "<text>" + TxtUtils.escapeHtml(text) + "</text>\n" + //
                "</navLabel>\n" + //
                "<content src=\"" + url + "\"/>\n" + //
                "</navPoint>"; //
    }

    static volatile int convertThreads;

    /** About how much text a thread hyphenates at a time. */
    private static final int BATCH_CHARS = 64 * 1024;

    public boolean convert(String inputFile, String toName, boolean fixHTML, Map<String, String> notes) {

        try (EpubZipWriter zos = new EpubZipWriter(new File(toName))) {
            // Written stored, as EpubExtractor writes what it changes: deflating at level 0 is a
            // second copy through zlib, and it was most of the time an illustrated book took
            final int time = EpubZipWriter.dosTime(System.currentTimeMillis());

            zos.stored("mimetype", "application/epub+zip".getBytes(), time);
            zos.stored("META-INF/container.xml", container_xml.getBytes(), time);

            String encoding = findHeaderEncoding(inputFile);
            List<String> titles = getFb2Titles(inputFile, encoding);

            String ncx = genetateNCX(titles);
            zos.stored("OEBPS/fb2.ncx", ncx.getBytes(), time);

            // the images come out of the text as files of their own, listed for foliate to load
            final StringBuilder manifest = new StringBuilder();
            final Set<String> written = new HashSet<>();
            Fb2Xhtml.Images images = (file, contentType, base64) -> {
                if (!written.add(file)) {
                    return;
                }
                try {
                    byte[] bytes = Base64.decode(base64, Base64.DEFAULT);
                    zos.stored("OEBPS/" + file, bytes, time);
                    manifest.append("  <item id=\"img").append(written.size()).append("\" href=\"").append(file)
                            .append("\" media-type=\"").append(TextUtils.htmlEncode(contentType)).append("\"/>\n");
                } catch (Exception e) {
                    LOG.e(e, file);
                }
            };

            List<SimpleMeta> replacements = AppData.get().getAllTextReplaces();
            ByteArrayOutputStream generateFb2File = generateFb2File(inputFile, encoding, fixHTML, notes, replacements, images);
            zos.stored("OEBPS/fb2.fb2", generateFb2File.toByteArray(), time);
            zos.stored("OEBPS/content.opf", content_opf.replace(" </manifest>", manifest + " </manifest>").getBytes(), time);
            LOG.d("Fb2Context convert true");
            return true;
        } catch (Exception e) {
            LOG.d("Fb2Context convert false error");
            LOG.e(e);
        } catch (Throwable e) {
            LOG.e(e);
        }
        LOG.d("Fb2Context convert false");
        // The writer closes what it had into a whole zip; a book cut short must not open as if
        // it were all there, and Fb2Context's second try (fixXML) only comes when it does not
        new File(toName).delete();
        return false;
    }

    /**
     * Some text on its way through: the pieces of a few lines, which of them are hyphenated, and
     * the place in the markup the first of them starts at.
     */
    private static final class Batch {
        final List<String> pieces = new ArrayList<>();
        final List<Boolean> hyphenate = new ArrayList<>();
        HypenUtils.TokenizerState start;
        int chars;
        boolean any;
        Future<String[]> done;
    }

    /**
     * The book as one XHTML document, its text hyphenated.
     *
     * An FB2 is one file, so it is cut where EpubExtractor cuts an EPUB - between files - is not
     * possible. Instead this thread goes through the lines in order, doing everything that
     * depends on what came before (heading anchors, the capital letter, where the body ends), and
     * cuts the text into batches of some {@link #BATCH_CHARS}. The hyphenator carries its place in
     * the markup from one line to the next - inside a tag, an entity, a stylesheet - so each batch
     * is given the place the one before it ended, found by {@link HypenUtils#scan}, which is much
     * cheaper than hyphenating. The batches are hyphenated on several threads and written out in
     * order, so the book is the very one a single thread writes.
     */
    public ByteArrayOutputStream generateFb2File(String fb2, String encoding, boolean fixXML, Map<String, String> notes, List<SimpleMeta> replacements, Fb2Xhtml.Images images) throws Exception {
        BufferedReader input = new BufferedReader(new InputStreamReader(new FileInputStream(fb2), encoding));

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        PrintWriter writer = new PrintWriter(out);
        String line;

        int count = 0;

        // Read once, not on every line: AppState.get() takes a lock
        final AppState state = AppState.get();
        final BookCSS css = BookCSS.get();
        final boolean hyphens = css.isAutoHypens;
        final boolean textReplacement = state.isEnableTextReplacement;
        final boolean bionic = state.isBionicMode;
        final boolean footNotes = state.isShowFooterNotesInText;
        final boolean capital = css.isCapitalLetter;
        final boolean dropEmptyLines = css.documentStyle == BookCSS.STYLES_ONLY_USER || fixXML;
        final boolean isProcess = textReplacement || (hyphens && TxtUtils.isNotEmpty(AppSP.get().hypenLang));

        if (hyphens) {
            HypenUtils.applyLanguage(AppSP.get().hypenLang);
        }

        boolean isFindBodyEnd = false;

        long init = System.currentTimeMillis();

        boolean firstLine = true;

        boolean ready = true;
        // The skeleton that makes the FictionBook markup a document with a body - see Fb2Xhtml.
        // Without it foliate's paginator measures a null body and the book falls back to MuPDF.
        final Fb2Xhtml xhtml = new Fb2Xhtml(images);

        final int threads = convertThreads > 0 ? convertThreads : 1 /* host: bounded single-thread conversion */;
        final AtomicInteger threadNumber = new AtomicInteger();
        final ExecutorService pool = threads <= 1 ? null : Executors.newFixedThreadPool(threads, runnable -> {
            final Thread thread = new Thread(runnable, "Fb2Convert-" + threadNumber.incrementAndGet());
            thread.setDaemon(true);
            return thread;
        });
        final ArrayDeque<Batch> queue = new ArrayDeque<>();
        // Where the hyphenator is in the markup at the end of the text read so far
        final HypenUtils.TokenizerState scan = new HypenUtils.TokenizerState();
        Batch batch = new Batch();
        batch.start = scan.copy();

        try {
            while ((line = input.readLine()) != null) {
                if (TempHolder.get().loadingCancelled.get()) {
                    break;
                }
                if (dropEmptyLines) {
                    line = line.replace("<empty-line/>", "");
                }

                if (firstLine) {
                    List<String> encodings = Arrays.asList("utf-8", "windows-1251", "Windows-1251", "windows-1252", "Windows-1252");
                    for (String e : encodings) {
                        if (line.contains(e)) {
                            line = line.replace(e, "utf-8");
                            break;
                        }
                    }
                    firstLine = false;
                    writer.println(xhtml.apply(line));
                    continue;
                }

                if (fixXML) {
                    line = line.replace("l:href==", "l:href=");
                }

                line = accurateLine(line);


                if (footNotes) {
                    line = includeFooterNotes(line, notes, "OEBPS/fb2.fb2");
                }

                String subLine[] = line.split("</");

                line = null;

                for (int i = 0; i < subLine.length; i++) {
                    if (i == 0) {
                        line = subLine[i];
                    } else {
                        line = "</" + subLine[i];
                    }

                    if (!isFindBodyEnd) {

                        int indexOf = line.indexOf("</title>");
                        if (indexOf >= 0) {
                            ready = true;
                            count++;
                            line = line.substring(0, indexOf) + "<a id=\"" + count + "\"></a>" + line.substring(indexOf);
                        }

                        if (capital && ready) {
                            int indexP = line.indexOf("<p");
                            if (indexP >= 0) {
                                line = capitalLetter(line, indexP);
                                ready = false;
                            }
                        }
                    }

                    if (!isFindBodyEnd && line.contains("<binary")) {
                        isFindBodyEnd = true;
                    }

                    final boolean hyphenate = !isFindBodyEnd && isProcess;
                    if (hyphenate) {
                        // Replaced here, in order, so the place in the markup is found in the
                        // text the hyphenator will see
                        // (applyHypnes returns an empty line untouched)
                        if (textReplacement && !line.isEmpty()) {
                            line = HypenUtils.replace(line, replacements);
                        }
                        HypenUtils.scan(scan, line);
                        batch.any = true;
                    }
                    batch.pieces.add(line);
                    batch.hyphenate.add(hyphenate);
                    batch.chars += line.length();
                }

                if (batch.chars >= BATCH_CHARS) {
                    submit(batch, pool, bionic, hyphens);
                    queue.addLast(batch);
                    batch = new Batch();
                    batch.start = scan.copy();
                    // Out with what is done; and no further ahead than the threads can use
                    while (!queue.isEmpty() && (queue.peekFirst().done.isDone() || queue.size() > 4 * threads)) {
                        write(queue.pollFirst(), writer, xhtml);
                    }
                }
            }
            submit(batch, pool, bionic, hyphens);
            queue.addLast(batch);
            while (!queue.isEmpty()) {
                write(queue.pollFirst(), writer, xhtml);
            }
        } finally {
            if (pool != null) {
                pool.shutdownNow();
            }
            input.close();
        }

        long delta = System.currentTimeMillis() - init;
        LOG.d("generateFb2File", delta / 1000.0, "threads", threads);
        writer.close();

        return out;
    }

    /** Hyphenates a batch on the pool, or here when there is none. */
    private static void submit(final Batch batch, final ExecutorService pool, final boolean bionic,
                               final boolean hyphens) {
        final Callable<String[]> job = () -> {
            final String[] result = new String[batch.pieces.size()];
            HypenUtils.setTokenizerState(batch.start);
            for (int i = 0; i < result.length; i++) {
                final String piece = batch.pieces.get(i);
                // The replacements were made when the batch was read
                result[i] = batch.hyphenate.get(i)
                        ? HypenUtils.applyHypnes(piece, null, bionic, hyphens, false)
                        : piece;
            }
            return result;
        };
        if (pool != null && batch.any) {
            batch.done = pool.submit(job);
        } else {
            final FutureTask<String[]> here = new FutureTask<>(job);
            here.run();
            batch.done = here;
        }
    }

    /** Writes a batch, in order: the XHTML skeleton and the pictures are made as it goes. */
    private static void write(final Batch batch, final PrintWriter writer, final Fb2Xhtml xhtml) throws Exception {
        final String[] pieces;
        try {
            pieces = batch.done.get();
        } catch (ExecutionException e) {
            final Throwable cause = e.getCause();
            throw cause instanceof Exception ? (Exception) cause : new Exception(cause);
        }
        for (String piece : pieces) {
            writer.print(xhtml.apply(piece));
        }
    }

    public String capitalLetter(String line, int indexOf) {
        String anchor = "<p";
        if (indexOf >= 0) {
            anchor = ">";
            indexOf = line.indexOf('>', indexOf);
        }
        if (indexOf >= 0 && line.length() - anchor.length() - indexOf >= 3) {
            indexOf = indexOf + anchor.length();

            if (line.charAt(indexOf) != '<') {

                if (!Character.isLetter(line.charAt(indexOf))) {
                    indexOf++;
                }

                if (!Character.isLetter(line.charAt(indexOf))) {
                    indexOf++;
                }

                if (Character.isLetter(line.charAt(indexOf))) {
                    line = line.substring(0, indexOf) + "<letter>" + line.substring(indexOf, indexOf + 1) + "</letter>" + line.substring(indexOf + 1);
                    LOG.d("check-line-new", line);
                }
            }

        }
        return line;
    }

}
