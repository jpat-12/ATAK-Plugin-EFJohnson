package com.efjlink.core.cot;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Removes detail elements that only describe the sending device, before a
 * message goes on the air. Used on outbound CoT the device itself produced,
 * never as a parser for received data.
 */
public final class CotSlimmer {

    /** Elements ATAK adds that other units do not need over a narrow channel. */
    public static final String[] DEFAULT_DROPPED = {
            "takv", "precisionlocation", "status", "uid", "_flow-tags_",
    };

    private final Pattern[] patterns;

    public CotSlimmer(String... elementNames) {
        patterns = new Pattern[elementNames.length * 2];
        int i = 0;
        for (String name : elementNames) {
            final String q = Pattern.quote(name);
            patterns[i++] = Pattern.compile("<" + q + "(\\s[^>]*)?/>");
            patterns[i++] = Pattern.compile("<" + q + "(\\s[^>]*)?>.*?</" + q + "\\s*>", Pattern.DOTALL);
        }
    }

    public static CotSlimmer defaults() {
        return new CotSlimmer(DEFAULT_DROPPED);
    }

    public String slim(String xml) {
        String out = xml;
        for (Pattern p : patterns) {
            out = p.matcher(out).replaceAll(Matcher.quoteReplacement(""));
        }
        return out;
    }
}
