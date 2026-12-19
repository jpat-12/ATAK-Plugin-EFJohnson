package com.efjlink.core.cot;

/**
 * The few attributes of a CoT {@code <event>} the link needs: uid, type and time.
 *
 * <p>Received XML comes off the air from anyone on the channel, so this reads
 * only the root element's attributes with a plain scanner, and refuses any
 * document with a DOCTYPE or entity declaration before ATAK's own parser sees it.
 */
public final class CotInfo {

    public final String uid;
    public final String type;
    public final String time;

    private CotInfo(String uid, String type, String time) {
        this.uid = uid;
        this.type = type;
        this.time = time;
    }

    /** Key used to spot the same event arriving twice. */
    public String dedupeKey() {
        return uid + "|" + type + "|" + time;
    }

    /** Returns the event's attributes, or {@code null} if the text is not an acceptable CoT event. */
    public static CotInfo parse(String xml) {
        if (xml == null || xml.indexOf("<!") >= 0) {
            return null;
        }
        int start = xml.indexOf("<event");
        if (start < 0) {
            return null;
        }
        // Only an XML declaration may come before <event>.
        final String before = xml.substring(0, start).trim();
        if (!before.isEmpty() && !(before.startsWith("<?xml") && before.endsWith("?>")
                && before.indexOf('<', 1) < 0)) {
            return null;
        }
        final int tagEnd = xml.indexOf('>', start);
        if (tagEnd < 0) {
            return null;
        }
        final char after = xml.charAt(start + 6);
        if (!Character.isWhitespace(after) && after != '>' && after != '/') {
            return null;
        }
        final String tag = xml.substring(start + 6, tagEnd);
        final String uid = attr(tag, "uid");
        final String type = attr(tag, "type");
        if (uid == null || uid.isEmpty() || type == null || type.isEmpty()) {
            return null;
        }
        final String time = attr(tag, "time");
        return new CotInfo(uid, type, time == null ? "" : time);
    }

    static String attr(String tag, String name) {
        int i = 0;
        while (i < tag.length()) {
            final int at = tag.indexOf(name, i);
            if (at < 0) {
                return null;
            }
            final boolean boundaryBefore = at == 0 || Character.isWhitespace(tag.charAt(at - 1));
            int j = at + name.length();
            while (j < tag.length() && Character.isWhitespace(tag.charAt(j))) {
                j++;
            }
            if (boundaryBefore && j < tag.length() && tag.charAt(j) == '=') {
                j++;
                while (j < tag.length() && Character.isWhitespace(tag.charAt(j))) {
                    j++;
                }
                if (j < tag.length() && (tag.charAt(j) == '"' || tag.charAt(j) == '\'')) {
                    final char q = tag.charAt(j);
                    final int close = tag.indexOf(q, j + 1);
                    if (close < 0) {
                        return null;
                    }
                    return unescape(tag.substring(j + 1, close));
                }
            }
            i = at + name.length();
        }
        return null;
    }

    private static String unescape(String s) {
        if (s.indexOf('&') < 0) {
            return s;
        }
        return s.replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"")
                .replace("&apos;", "'").replace("&amp;", "&");
    }
}
