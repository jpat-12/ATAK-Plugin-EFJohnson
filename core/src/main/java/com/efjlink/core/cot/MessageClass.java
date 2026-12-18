package com.efjlink.core.cot;

/**
 * What kind of CoT a message is, in the order it gets the channel:
 * position (PLI) first, then chat, then map data (report section 3.5).
 */
public enum MessageClass {
    PLI(0, "Position"),
    CHAT(1, "Chat"),
    MAP(2, "Map data");

    private final int priority;
    private final String title;

    MessageClass(int priority, String title) {
        this.priority = priority;
        this.title = title;
    }

    /** Lower goes first. */
    public int priority() {
        return priority;
    }

    public String title() {
        return title;
    }

    /**
     * Chat is any {@code b-t-f} event. The device's own atom ({@code a-...} with
     * the device uid) is PLI. Everything else, markers, shapes and routes included,
     * is map data.
     */
    public static MessageClass classify(String type, String uid, String selfUid) {
        if (type != null && type.startsWith("b-t-f")) {
            return CHAT;
        }
        if (type != null && type.startsWith("a-") && uid != null && uid.equals(selfUid)) {
            return PLI;
        }
        return MAP;
    }
}
