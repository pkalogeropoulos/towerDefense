package io.github.pkalogerop.towerDefense.tools.maps;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class TmxLayersTest {

    private static String map() {
        StringBuilder csv = new StringBuilder();
        for (int i = 0; i < 200; i++) csv.append(i % 7).append(i == 199 ? "" : ",").append(i % 20 == 19 ? "\n" : "");
        return "<map>\n <layer id=\"1\" name=\"ground\" width=\"20\" height=\"10\">\n  <data encoding=\"csv\">\n" + csv
                + "</data>\n </layer>\n <objectgroup name=\"path\"><object name=\"road\"/></objectgroup>\n</map>\n";
    }

    @Test
    void readsALayerRowByRowFromTheTop() {
        int[][] g = TmxLayers.read(map(), "ground");
        assertEquals(0, g[0][0]);
        assertEquals(19 % 7, g[0][19], "last tile of the first row");
        assertEquals(20 % 7, g[1][0], "first tile of the second row");
        assertTrue(TmxLayers.has(map(), "ground"));
        assertFalse(TmxLayers.has(map(), "decor"));
        assertThrows(IllegalArgumentException.class, () -> TmxLayers.read(map(), "decor"));
    }

    @Test
    void replacingALayerKeepsEverythingElseAsItWas() {
        int[][] g = TmxLayers.read(map(), "ground");
        g[3][4] = 99;
        String out = TmxLayers.replace(map(), "ground", g);
        assertEquals(99, TmxLayers.read(out, "ground")[3][4]);
        assertTrue(out.contains("<objectgroup name=\"path\"><object name=\"road\"/></objectgroup>"), "paths untouched");
        String roundTrip = TmxLayers.replace(map(), "ground", TmxLayers.read(map(), "ground"));
        assertTrue(java.util.Arrays.deepEquals(TmxLayers.read(map(), "ground"), TmxLayers.read(roundTrip, "ground")),
                "a round trip changes no tile");
    }
}
