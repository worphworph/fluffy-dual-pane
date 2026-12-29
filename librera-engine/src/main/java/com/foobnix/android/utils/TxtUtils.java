package com.foobnix.android.utils;
import java.util.Locale;
import java.util.regex.Pattern;
import android.os.Build;
/** Exact required upstream Librera text conversion helpers, isolated from its app utilities. */
public final class TxtUtils {
 public static final String NON_BREAKE_SPACE="\u00A0";
 public static String LONG_DASH1="\u2013";
 public static String LONG_DASH2="\u2014";
    public static String replaceBBTag(String text, String tag, String openHtml, String closeHtml) {
        text = text.replace("[" + tag + "]", openHtml)
                   .replace("[/" + tag + "]", closeHtml)
                   .replace("[" + tag.toUpperCase(Locale.US) + "]", openHtml)
                   .replace("[/" + tag.toUpperCase(Locale.US) + "]", closeHtml);
        if (text.contains("&lt;")) {
            text = text.replace("&lt;" + tag + "&gt;", openHtml)
                       .replace("&lt;/" + tag + "&gt;", closeHtml)
                       .replace("&lt;" + tag.toUpperCase(Locale.US) + "&gt;", openHtml)
                       .replace("&lt;/" + tag.toUpperCase(Locale.US) + "&gt;", closeHtml);
        }
        return text;
    }

    public static String convertBBCodeToHtml(String text) {
        if (text == null || text.length() < 3) {
            return text;
        }
        if (!text.contains("[") && !text.contains("&lt;")) {
            return text;
        }

        text = replaceBBTag(text, "i", "<i>", "</i>");
        text = replaceBBTag(text, "em", "<em>", "</em>");
        text = replaceBBTag(text, "b", "<b>", "</b>");
        text = replaceBBTag(text, "strong", "<strong>", "</strong>");
        text = replaceBBTag(text, "u", "<span style=\"text-decoration:underline;\">", "</span>");
        text = replaceBBTag(text, "s", "<span style=\"text-decoration:line-through;\">", "</span>");
        text = replaceBBTag(text, "strike", "<span style=\"text-decoration:line-through;\">", "</span>");
        text = replaceBBTag(text, "h1", "<h1>", "</h1>");
        text = replaceBBTag(text, "h2", "<h2>", "</h2>");
        text = replaceBBTag(text, "h3", "<h3>", "</h3>");
        text = replaceBBTag(text, "h4", "<h4>", "</h4>");
        text = replaceBBTag(text, "h5", "<h5>", "</h5>");
        text = replaceBBTag(text, "h6", "<h6>", "</h6>");
        text = replaceBBTag(text, "sub", "<sub>", "</sub>");
        text = replaceBBTag(text, "sup", "<sup>", "</sup>");
        text = replaceBBTag(text, "code", "<code>", "</code>");
        text = replaceBBTag(text, "center", "<span style=\"display:block; text-align:center;\">", "</span>");
        text = replaceBBTag(text, "left", "<span style=\"display:block; text-align:left;\">", "</span>");
        text = replaceBBTag(text, "right", "<span style=\"display:block; text-align:right;\">", "</span>");
        text = replaceBBTag(text, "quote", "<blockquote style=\"border-left:3px solid #888; padding-left:10px;\">", "</blockquote>");
        text = replaceBBTag(text, "list", "<ul>", "</ul>");
        text = replaceBBTag(text, "ul", "<ul>", "</ul>");
        text = replaceBBTag(text, "ol", "<ol>", "</ol>");
        text = replaceBBTag(text, "li", "<li>", "</li>");
        text = replaceBBTag(text, "table", "<table>", "</table>");
        text = replaceBBTag(text, "tr", "<tr>", "</tr>");
        text = replaceBBTag(text, "th", "<th>", "</th>");
        text = replaceBBTag(text, "td", "<td>", "</td>");
        text = replaceBBTag(text, "pre", "<pre>", "</pre>");

        text = replaceBBTag(text, "spoiler", "", "");

        if (text.contains("[")) {
            text = text.replace("[hr]", "<hr/>").replace("[HR]", "<hr/>")
                       .replace("[br]", "<br/>").replace("[BR]", "<br/>")
                       .replace("[*]", "<li>");

            text = text.replaceAll("(?i)\\[(?:url|video)\\]([^\\[\\]\"<>]+)\\[/(?:url|video)\\]", "<a href=\"$1\">$1</a>");
            text = text.replaceAll("(?i)\\[img\\]([^\\[\\]\"<>]+)\\[/img\\]", "<img src=\"$1\"/>");

            if (text.contains("=")) {
                text = text.replaceAll("(?i)\\[list=[^\\]]*\\]", "<ul>");
                text = text.replaceAll("(?i)\\[spoiler=([^\\]]+)\\]", "<b><i>$1</i></b>");
                text = text.replaceAll("(?i)\\[quote=([^\\]]+)\\]", "<blockquote style=\"border-left:3px solid #888; padding-left:10px;\"><b><i>$1</i></b>");
                text = text.replaceAll("(?i)\\[color=([^\\]]+)\\](.*?)\\[/color\\]", "<span style=\"color:$1\">$2</span>");
                text = text.replaceAll("(?i)\\[size=([0-9]+)%?\\](.*?)\\[/size\\]", "<span style=\"font-size:$1%\">$2</span>");
                text = text.replaceAll("(?i)\\[font=([^\\]]+)\\](.*?)\\[/font\\]", "<span style=\"font-family:$1\">$2</span>");
                text = text.replaceAll("(?i)\\[url=([^\\]\"<>]+)\\]", "<a href=\"$1\">");
                text = text.replaceAll("(?i)\\[code=[^\\]]*\\]", "<code>");
            }
            text = text.replace("[/url]", "</a>").replace("[/URL]", "</a>");
        }

        return text;
    }

    public static String toBionicWord(String w) {
        LOG.d("toBionicWord", w);
        int length = w.length();
        if (length == 1) {
            if (!w.equals("a")) {
                return w;
            }
            w = "<b>" + w + "</b>";
        } else {
            int half = length / 2;
            if (length > 4) {
                half += length % 2;
            }

            w = "<b>" + w.substring(0, half) + "</b>" + w.substring(half);
        }
        LOG.d("toBionicWord", w);
        return w;
    }

    public static String replaceAll(String input, String regex, String replacement) {
        try {
            if (Build.VERSION.SDK_INT >= 26) {
                return Pattern.compile(regex, Pattern.UNICODE_CASE)
                              .matcher(input)
                              .replaceAll(replacement);
            } else {
                return Pattern.compile(regex)
                              .matcher(input)
                              .replaceAll(replacement);
            }
        } catch (Exception e) {
            LOG.e(e);
            return Pattern.compile(regex)
                          .matcher(input)
                          .replaceAll(replacement);
        }
    }

    public static String escapeHtml(CharSequence text) {
        StringBuilder out = new StringBuilder();
        withinStyle(out, text, 0, text.length());
        return out.toString();
    }

    private static void withinStyle(StringBuilder out, CharSequence text, int start, int end) {
        for (int i = start; i < end; i++) {
            char c = text.charAt(i);

            if (c == '<') {
                out.append("&lt;");
            } else if (c == '>') {
                out.append("&gt;");
            } else if (c == '&') {
                out.append("&amp;");
            } else if (c >= 0xD800 && c <= 0xDFFF) {
                if (c < 0xDC00 && i + 1 < end) {
                    char d = text.charAt(i + 1);
                    if (d >= 0xDC00 && d <= 0xDFFF) {
                        i++;
                        int codepoint = 0x010000 | c - 0xD800 << 10 | d - 0xDC00;
                        out.append("&#")
                           .append(codepoint)
                           .append(";");
                    }
                }
            } else if (c > 0x7E || c < ' ') {
                out.append("&#")
                   .append((int) c)
                   .append(";");
            } else if (c == ' ') {
                // Numeric, not &nbsp;: what this escapes goes into a converted book's XHTML and
                // NCX, which foliate parses as XML - where &nbsp; is undefined and the whole file
                // fails to parse, leaving a blank page or an empty table of contents
                while (i + 1 < end && text.charAt(i + 1) == ' ') {
                    out.append("&#160;");
                    i++;
                }

                out.append(' ');
            } else {
                out.append(c);
            }
        }
    }

    public static boolean isEmpty(String txt) {
        return txt == null || txt.trim()
                                 .length() == 0;
    }

    public static boolean isNotEmpty(String txt) {
        return !isEmpty(txt);
    }
}
