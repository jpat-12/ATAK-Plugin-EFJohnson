package com.efjlink.core.position;

import com.efjlink.core.position.NmeaPositionParser.Result;
import com.efjlink.core.position.NmeaPositionParser.Status;
import com.efjlink.core.sim.SyntheticNmea;

import org.junit.Test;

import static com.efjlink.core.sim.SyntheticNmea.sentence;
import static com.efjlink.core.sim.SyntheticNmea.tag;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/** Positions and unit ids are made up, except the textbook sentences marked as such. */
public class NmeaPositionParserTest {

    private static Result ok(String line) {
        final Result r = NmeaPositionParser.parse(line);
        assertEquals(r.reason, Status.FIX, r.status);
        return r;
    }

    private static void is(Status expected, String line) {
        assertEquals(line, expected, NmeaPositionParser.parse(line).status);
    }

    /** Checksums here were not computed by our own code: these two lines are widely published examples. */
    @Test
    public void readsThePublishedExampleSentences() {
        final RadioPosition rmc = ok("$GPRMC,123519,A,4807.038,N,01131.000,E,022.4,084.4,230394,003.1,W*6A").position;
        assertEquals(48 + 7.038 / 60, rmc.lat, 1e-9);
        assertEquals(11 + 31.0 / 60, rmc.lon, 1e-9);
        assertEquals(22.4 * 1852 / 3600, rmc.speedMps, 1e-9);
        assertEquals(84.4, rmc.courseDegrees, 0);
        assertEquals("123519", rmc.utcTime);
        assertEquals("", rmc.unitId);

        final RadioPosition gga = ok("$GPGGA,123519,4807.038,N,01131.000,E,1,08,0.9,545.4,M,46.9,M,,*47").position;
        assertEquals(545.4 + 46.9, gga.haeMetres, 1e-9);
        assertEquals(0.9, gga.hdop, 0);
        assertTrue(Double.isNaN(gga.speedMps));
    }

    @Test
    public void southAndWestAreNegative() {
        final RadioPosition p = ok(sentence("GPGLL,1030.0000,S,02015.0000,W,010203,A")).position;
        assertEquals(-10.5, p.lat, 1e-9);
        assertEquals(-20.25, p.lon, 1e-9);
    }

    @Test
    public void altitudeIsLeftOutWithoutAGeoidSeparation() {
        assertTrue(Double.isNaN(ok(sentence("GPGGA,010203,1030.0,N,02015.0,E,1,05,1.0,100.0,M,,M,,")).position.haeMetres));
    }

    @Test
    public void readsTheUnitIdFromTheTagBlock() {
        assertEquals("7001234", ok(SyntheticNmea.rmc("7001234", 10.5, 20.25, 0)).position.unitId);
    }

    @Test
    public void generatorAndParserAgree() {
        for (double[] p : new double[][]{{10.5, 20.25}, {-33.999999, 151.000001}, {0.0001, -179.9999}, {89.9, 0.5}}) {
            final RadioPosition r = ok(SyntheticNmea.rmc("X", p[0], p[1], 86_399_000L)).position;
            assertEquals(p[0], r.lat, 2e-6);
            assertEquals(p[1], r.lon, 2e-6);
            assertEquals("235959", r.utcTime);
        }
    }

    @Test
    public void saysWhenTheRadioHasNoFix() {
        is(Status.NO_FIX, sentence("GPRMC,010203,V,,,,,,,010100,,"));
        is(Status.NO_FIX, sentence("GPRMC,010203,A,1030.0,N,02015.0,E,,,010100,,,N"));
        is(Status.NO_FIX, sentence("GPGGA,010203,,,,,0,00,,,M,,M,,"));
        is(Status.NO_FIX, sentence("GPGLL,,,,,010203,V"));
        is(Status.NO_FIX, sentence("GPRMC,010203,A,0000.0,N,00000.0,E,,,010100,,"));
    }

    @Test
    public void ignoresOtherSentences() {
        is(Status.IGNORED, sentence("GPGSV,1,1,00"));
        is(Status.IGNORED, sentence("PEFJ,anything"));
    }

    @Test
    public void refusesDamagedOrHostileInput() {
        is(Status.INVALID, null);
        is(Status.INVALID, "");
        is(Status.INVALID, "$GPRMC,123519,A,4807.038,N,01131.000,E,022.4,084.4,230394,003.1,W*6B");
        is(Status.INVALID, "$GPRMC,123519,A,4807.038,N,01131.000,E,022.4,084.4,230394,003.1,W");
        is(Status.INVALID, sentence("GPRMC,010203,A,9930.0,N,02015.0,E,,,010100,,"));
        is(Status.INVALID, sentence("GPRMC,010203,A,1060.0,N,02015.0,E,,,010100,,"));
        is(Status.INVALID, sentence("GPRMC,010203,A,1030.0,X,02015.0,E,,,010100,,"));
        is(Status.INVALID, sentence("GPRMC,010203,A,10NaN,N,02015.0,E,,,010100,,"));
        is(Status.INVALID, sentence("GPRMC,010203,A,1030.0,N,02015.0,E,-5,,010100,,"));
        is(Status.INVALID, sentence("GPRMC,010203,A,1030.0"));
        is(Status.INVALID, "\\s:1*00\\" + sentence("GPRMC,010203,A,1030.0,N,02015.0,E,,,010100,,"));
        is(Status.INVALID, tag("a\"b<c") + sentence("GPRMC,010203,A,1030.0,N,02015.0,E,,,010100,,"));
        is(Status.INVALID, tag("1234567890123456") + sentence("GPRMC,010203,A,1030.0,N,02015.0,E,,,010100,,"));
    }
}
