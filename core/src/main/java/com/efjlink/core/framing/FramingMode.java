package com.efjlink.core.framing;

/** The framing choices offered in the plugin's settings. */
public enum FramingMode {
    SLIP("SLIP (RFC 1055)"),
    LENGTH_CRC("Length + CRC-16");

    private final String title;

    FramingMode(String title) {
        this.title = title;
    }

    public String title() {
        return title;
    }

    public FrameCodec codec(int maxPayload) {
        switch (this) {
            case LENGTH_CRC:
                return new LengthCrcCodec(maxPayload);
            case SLIP:
            default:
                return new SlipCodec(maxPayload);
        }
    }

    /** Parses a stored setting, falling back to SLIP for anything unknown. */
    public static FramingMode fromName(String name) {
        if (name != null) {
            for (FramingMode m : values()) {
                if (m.name().equals(name)) {
                    return m;
                }
            }
        }
        return SLIP;
    }
}
