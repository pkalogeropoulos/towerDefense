package io.github.pkalogerop.towerDefense.tools.maps;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class MapDecoratorTest {

    /** grass: plain 1, variants 50-55; sand: plain 2, variants 60-61; road 10; decor 90. */
    private static final MapDecorator.Ground GROUND = new MapDecorator.Ground(
            Map.of("grass", 1, "sand", 2),
            Map.of("grass", List.of(50, 51, 52, 53, 54, 55), "sand", List.of(60, 61)),
            Map.of(1, "grass", 50, "grass", 51, "grass", 52, "grass", 53, "grass", 54, "grass", 55, "grass",
                    2, "sand", 60, "sand", 61, "sand"));

    /** A grass map with a road on row 4 and a decoration on (0, 0). */
    private static String map() {
        StringBuilder ground = new StringBuilder(), decor = new StringBuilder();
        for (int r = 0; r < 10; r++) {
            for (int c = 0; c < 20; c++) {
                String sep = r == 9 && c == 19 ? "" : ",";
                ground.append(r == 4 ? 10 : 1).append(sep);
                decor.append(r == 0 && c == 0 ? 90 : 0).append(sep);
            }
        }
        return "<map>\n <layer id=\"1\" name=\"ground\" width=\"20\" height=\"10\">\n  <data encoding=\"csv\">\n" + ground
                + "</data>\n </layer>\n <layer id=\"2\" name=\"decor\" width=\"20\" height=\"10\">\n  <data encoding=\"csv\">\n"
                + decor + "</data>\n </layer>\n</map>\n";
    }

    @Test
    void sprinklesVariantsOnPlainGroundOnlyWithoutRepeatingNeighbours() {
        String out = MapDecorator.decorate(map(), GROUND, "level1.tmx");
        int[][] g = MapConverter.layer(out, "ground");
        int variants = 0;
        for (int r = 0; r < 10; r++) {
            for (int c = 0; c < 20; c++) {
                if (r == 4) {
                    assertEquals(10, g[r][c], "roads never change");
                    continue;
                }
                assertTrue(g[r][c] == 1 || (g[r][c] >= 50 && g[r][c] <= 55), "grass stays grass: " + g[r][c]);
                if (g[r][c] != 1) {
                    variants++;
                    if (c > 0) assertNotEquals(g[r][c], g[r][c - 1], "same variant next to itself at " + c + "," + r);
                    if (r > 0) assertNotEquals(g[r][c], g[r - 1][c], "same variant above itself at " + c + "," + r);
                }
            }
        }
        assertTrue(variants > 180 * 0.2 && variants < 180 * 0.5, "about a third of the plain tiles: " + variants);
        assertEquals(MapConverter.layer(map(), "decor")[0][0], MapConverter.layer(out, "decor")[0][0], "decor untouched");
    }

    @Test
    void theSameMapAlwaysLooksTheSameAndReRunningIsStable() {
        String once = MapDecorator.decorate(map(), GROUND, "level1.tmx");
        assertEquals(once, MapDecorator.decorate(map(), GROUND, "level1.tmx"), "deterministic");
        assertEquals(once, MapDecorator.decorate(once, GROUND, "level1.tmx"), "re-running resets, then decorates the same");
        assertNotEquals(once, MapDecorator.decorate(map(), GROUND, "level2.tmx"), "another map, another pattern");
    }
}
