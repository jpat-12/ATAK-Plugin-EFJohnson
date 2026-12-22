package com.efjlink.core.position;

/**
 * Reads the position sentences of NMEA 0183: RMC, GGA and GLL.
 *
 * <p>NMEA 0183 is the format the P25 Tier 1 Location Services standard
 * (TIA-102.BAJB) uses between radios. Whether a 5112 passes those sentences to
 * its serial port unchanged is <b>not confirmed</b>; see docs/P25-DATA-CHECK.md.
 *
 * <p>Input comes off the air from anyone on the channel, so a sentence must have a
 * correct checksum and every field used must be in range, or it is refused.
 */
public final class NmeaPositionParser {

    /** What a sentence turned out to be. */
    public enum Status {
        /** A usable position. */
        FIX,
        /** Well formed, but the receiver says it has no valid fix. */
        NO_FIX,
        /** Well formed NMEA of a kind this parser does not use. */
        IGNORED,
        /** Bad checksum, bad field, or not NMEA at all. */
        INVALID
    }

    public static final class Result {
        public final Status status;
        /** Set only for {@link Status#FIX}. */
        public final RadioPosition position;
        /** Why, for {@link Status#INVALID}; otherwise null. */
        public final String reason;

        private Result(Status status, RadioPosition position, String reason) {
            this.status = status;
            this.position = position;
            this.reason = reason;
        }
    }

    /** NMEA allows 82 characters; receivers with extra decimals run over, so allow some slack. */
    static final int MAX_SENTENCE = 120;
    private static final int MAX_UNIT_ID = 15;
    private static final double KNOT_MPS = 1852.0 / 3600.0;

    private NmeaPositionParser() {
    }

    private static final class BadField extends Exception {
        private static final long serialVersionUID = 1L;

        BadField(String message) {
            super(message);
        }
    }

    /**
     * Parses one line: a sentence, optionally preceded by an NMEA 4.10 TAG block
     * whose {@code s:} field names the sending unit, for example
     * {@code \s:1234567*1C\$GPRMC,...*hh}.
     */
    public static Result parse(String line) {
        try {
            return parseLine(line == null ? "" : line.trim());
        } catch (BadField e) {
            return new Result(Status.INVALID, null, e.getMessage());
        }
    }

    private static Result parseLine(String line) throws BadField {
        String unitId = "";
        String sentence = line;
        if (line.startsWith("\\")) {
            final int close = line.indexOf('\\', 1);
            if (close < 0) {
                throw new BadField("unterminated TAG block");
            }
            unitId = unitIdFrom(checked(line.substring(1, close)));
            sentence = line.substring(close + 1);
        }
        if (!sentence.startsWith("$") || sentence.length() > MAX_SENTENCE) {
            throw new BadField("not an NMEA sentence");
        }
        final String[] f = checked(sentence.substring(1)).split(",", -1);
        final String address = f[0];
        // Proprietary sentences ($P...) have no talker id, so the last three letters mean nothing.
        if (address.length() != 5 || address.charAt(0) == 'P') {
            return new Result(Status.IGNORED, null, null);
        }
        switch (address.substring(2)) {
            case "RMC":
                return rmc(unitId, f);
            case "GGA":
                return gga(unitId, f);
            case "GLL":
                return gll(unitId, f);
            default:
                return new Result(Status.IGNORED, null, null);
        }
    }

    // $--RMC,time,status,lat,N/S,lon,E/W,knots,course,date,variation,E/W[,mode[,navStatus]]
    private static Result rmc(String unitId, String[] f) throws BadField {
        need(f, 10);
        if (!"A".equals(f[2]) || (f.length > 12 && "N".equals(f[12]))) {
            return noFix();
        }
        final double knots = optional(f[7], 0, 2000, "speed");
        return fix(unitId, f[3], f[4], f[5], f[6], Double.NaN, knots * KNOT_MPS,
                optional(f[8], 0, 360, "course"), Double.NaN, f[1]);
    }

    // $--GGA,time,lat,N/S,lon,E/W,quality,sats,hdop,altMsl,M,geoidSep,M,age,station
    private static Result gga(String unitId, String[] f) throws BadField {
        need(f, 13);
        if (f[6].isEmpty() || "0".equals(f[6])) {
            return noFix();
        }
        final double msl = optional(f[9], -1000, 30000, "altitude");
        final double geoid = optional(f[11], -200, 200, "geoid separation");
        // CoT wants height above the ellipsoid. Without the geoid separation the
        // sea-level figure would be tens of metres wrong, so leave it out.
        return fix(unitId, f[2], f[3], f[4], f[5], msl + geoid, Double.NaN, Double.NaN,
                optional(f[8], 0, 100, "HDOP"), f[1]);
    }

    // $--GLL,lat,N/S,lon,E/W,time,status[,mode]
    private static Result gll(String unitId, String[] f) throws BadField {
        need(f, 7);
        if (!"A".equals(f[6]) || (f.length > 7 && "N".equals(f[7]))) {
            return noFix();
        }
        return fix(unitId, f[1], f[2], f[3], f[4], Double.NaN, Double.NaN, Double.NaN, Double.NaN, f[5]);
    }

    private static Result noFix() {
        return new Result(Status.NO_FIX, null, null);
    }

    private static Result fix(String unitId, String lat, String ns, String lon, String ew, double hae,
                              double speed, double course, double hdop, String time) throws BadField {
        final double la = angle(lat, 2, 90, ns, 'N', 'S', "latitude");
        final double lo = angle(lon, 3, 180, ew, 'E', 'W', "longitude");
        if (la == 0 && lo == 0) {
            // A receiver that claims a fix at exactly 0,0 is reporting its defaults.
            return noFix();
        }
        return new Result(Status.FIX,
                new RadioPosition(unitId, la, lo, hae, speed, course, hdop, utc(time)), null);
    }

    /** Checks the {@code *hh} checksum and returns the text it covers. */
    private static String checked(String body) throws BadField {
        final int star = body.lastIndexOf('*');
        if (star < 0 || star != body.length() - 3) {
            throw new BadField("missing checksum");
        }
        final int hi = Character.digit(body.charAt(star + 1), 16);
        final int lo = Character.digit(body.charAt(star + 2), 16);
        if (hi < 0 || lo < 0) {
            throw new BadField("missing checksum");
        }
        final String covered = body.substring(0, star);
        if (checksum(covered) != hi * 16 + lo) {
            throw new BadField("wrong checksum");
        }
        return covered;
    }

    /** XOR of the characters, as NMEA 0183 defines it. */
    public static int checksum(String covered) {
        int x = 0;
        for (int i = 0; i < covered.length(); i++) {
            x ^= covered.charAt(i);
        }
        return x & 0xFF;
    }

    private static String unitIdFrom(String tagBlock) throws BadField {
        for (String field : tagBlock.split(",")) {
            if (field.startsWith("s:")) {
                final String id = field.substring(2);
                if (id.isEmpty() || id.length() > MAX_UNIT_ID) {
                    throw new BadField("bad unit id");
                }
                for (int i = 0; i < id.length(); i++) {
                    final char c = id.charAt(i);
                    final boolean ok = (c >= '0' && c <= '9') || (c >= 'A' && c <= 'Z')
                            || (c >= 'a' && c <= 'z') || c == '-' || c == '_';
                    if (!ok) {
                        throw new BadField("bad unit id");
                    }
                }
                return id;
            }
        }
        return "";
    }

    private static void need(String[] f, int count) throws BadField {
        if (f.length < count) {
            throw new BadField("too few fields");
        }
    }

    /** Degrees and decimal minutes run together: ddmm.mmmm or dddmm.mmmm. */
    private static double angle(String v, int degreeDigits, int max, String hemisphere, char positive,
                                char negative, String name) throws BadField {
        if (v.length() < degreeDigits + 2 || hemisphere.length() != 1) {
            throw new BadField("bad " + name);
        }
        final double degrees = number(v.substring(0, degreeDigits), name);
        final double minutes = number(v.substring(degreeDigits), name);
        final char h = hemisphere.charAt(0);
        final double value = degrees + minutes / 60.0;
        if (minutes >= 60 || value > max || (h != positive && h != negative)) {
            throw new BadField("bad " + name);
        }
        return h == negative ? -value : value;
    }

    private static double optional(String v, double min, double max, String name) throws BadField {
        if (v.isEmpty()) {
            return Double.NaN;
        }
        final double d = v.startsWith("-") ? -number(v.substring(1), name) : number(v, name);
        if (d < min || d > max) {
            throw new BadField("bad " + name);
        }
        return d;
    }

    /** Digits with at most one decimal point. Double.parseDouble alone would also take "1e9" or "NaN". */
    private static double number(String v, String name) throws BadField {
        int points = 0;
        int digits = 0;
        for (int i = 0; i < v.length(); i++) {
            final char c = v.charAt(i);
            if (c == '.') {
                points++;
            } else if (c >= '0' && c <= '9') {
                digits++;
            } else {
                throw new BadField("bad " + name);
            }
        }
        if (digits == 0 || points > 1) {
            throw new BadField("bad " + name);
        }
        return Double.parseDouble(v);
    }

    private static String utc(String v) throws BadField {
        if (v.isEmpty()) {
            return "";
        }
        if (v.length() < 6 || number(v, "time") >= 240000) {
            throw new BadField("bad time");
        }
        return v;
    }
}
