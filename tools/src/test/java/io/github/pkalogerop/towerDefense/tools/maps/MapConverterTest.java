package io.github.pkalogerop.towerDefense.tools.maps;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class MapConverterTest {

    private static final int N = MapConverter.N, E = MapConverter.E, S = MapConverter.S, W = MapConverter.W;

    /** Tiles as [col, row], rows from the top like in Tiled; -1 / 20 / 10 are off the map. */
    private static List<int[]> path(int... colRow) {
        java.util.ArrayList<int[]> p = new java.util.ArrayList<>();
        for (int i = 0; i < colRow.length; i += 2) p.add(new int[] {colRow[i], colRow[i + 1]});
        return p;
    }

    @Test
    void aPathJoinsEachTileToTheTilesBeforeAndAfterIt() {
        // In from the west on row 1, down at column 3, out at the bottom.
        int[][] mask = MapConverter.roadMask(List.of(path(-1, 1, 3, 1, 3, 10)));
        assertEquals(E | W, mask[1][0], "the first tile joins the map edge it enters from");
        assertEquals(E | W, mask[1][2]);
        assertEquals(W | S, mask[1][3], "the corner");
        assertEquals(N | S, mask[5][3]);
        assertEquals(N | S, mask[9][3], "the last tile joins the bottom edge it leaves through");
        assertEquals(0, mask[0][0], "no road elsewhere");
    }

    @Test
    void mergingAndCrossingRoadsGetSplitsAndCrossings() {
        int[][] merge = MapConverter.roadMask(List.of(path(-1, 2, 5, 2, 5, 10), path(5, -1, 5, 2)));
        assertEquals(N | S | W, merge[2][5], "a road from the north joins: a T");
        int[][] cross = MapConverter.roadMask(List.of(path(-1, 4, 20, 4), path(8, -1, 8, 10)));
        assertEquals(N | E | S | W, cross[4][8]);
        assertEquals("NESW", MapConverter.edges(cross[4][8]));
    }

    @Test
    void diagonalRoadsAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> MapConverter.roadMask(List.of(path(0, 0, 3, 3))));
    }

    private static MapConverter.Tileset tileset() {
        Map<String, Integer> roads = new HashMap<>();
        int gid = 10;
        for (String theme : List.of("grass", "sand")) {
            for (String e : List.of("NS", "EW", "ES", "NE", "NW", "SW", "ESW", "NES", "NEW", "NSW", "NESW", "N", "E", "S", "W")) {
                roads.put(theme + "/" + e, gid++);
            }
        }
        return new MapConverter.Tileset(Map.of("grass", 1, "sand", 2), roads, Map.of("tree_large", 90, "rocks_small", 91));
    }

    /** A 20 x 10 map in the OLD format: a straight road on row 4 (gid 94 on grass, 168 on sand), one bush. */
    private static String oldMap(int plain, int road, String pathName) {
        StringBuilder ground = new StringBuilder(), decor = new StringBuilder();
        for (int r = 0; r < 10; r++) {
            for (int c = 0; c < 20; c++) {
                ground.append(r == 4 ? road : plain).append(r == 9 && c == 19 ? "" : ",");
                decor.append(r == 0 && c == 0 ? 131 : 0).append(r == 9 && c == 19 ? "" : ",");
            }
            ground.append('\n');
            decor.append('\n');
        }
        return "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<map width=\"20\" height=\"10\" tilewidth=\"64\" tileheight=\"64\">\n"
                + " <tileset firstgid=\"1\" source=\"../tiles/terrain.tsx\"/>\n"
                + " <layer id=\"1\" name=\"ground\" width=\"20\" height=\"10\">\n  <data encoding=\"csv\">\n" + ground + "</data>\n </layer>\n"
                + " <layer id=\"2\" name=\"decor\" width=\"20\" height=\"10\">\n  <data encoding=\"csv\">\n" + decor + "</data>\n </layer>\n"
                + " <objectgroup id=\"3\" name=\"path\">\n  <object id=\"1\" name=\"" + pathName + "\" x=\"0\" y=\"0\">\n"
                + "   <polyline points=\"-32,288 1312,288\"/>\n  </object>\n"
                + "  <object id=\"2\" name=\"air\" x=\"0\" y=\"0\">\n   <polyline points=\"-32,32 1312,608\"/>\n  </object>\n"
                + " </objectgroup>\n</map>\n";
    }

    @Test
    void convertsRoadsThemeAndDecorAndKeepsThePaths() throws Exception {
        MapConverter.Tileset t = tileset();
        String converted = MapConverter.convert(oldMap(120, 94, "road"), t);
        assertTrue(converted.contains("../tiles/meadow.tsx"));
        assertTrue(converted.contains("points=\"-32,288 1312,288\""), "paths untouched");
        int[][] ground = MapConverter.layer(converted, "ground");
        assertEquals(t.road("grass", E | W), ground[4][7]);
        assertEquals(1, ground[3][7], "plain grass next to the road");
        assertEquals(1, ground[0][0], "the diagonal flight lane gets no road");
        assertEquals(90, MapConverter.layer(converted, "decor")[0][0], "the old big bush is a large tree now");

        int[][] sand = MapConverter.convertedGround(oldMap(194, 168, "road"), t);
        assertEquals(2, sand[0][5], "old sand tiles: the sand theme");
        assertEquals(t.road("sand", E | W), sand[4][0]);
    }

    @Test
    void theConverterUsesThePlainTileNotItsVariants(@org.junit.jupiter.api.io.TempDir java.nio.file.Path dir) throws Exception {
        java.nio.file.Path tsx = dir.resolve("t.tsx");
        java.nio.file.Files.writeString(tsx, "<tileset>"
                + "<tile id=\"0\"><properties><property name=\"kind\" value=\"plain\"/><property name=\"theme\" value=\"grass\"/></properties></tile>"
                + "<tile id=\"5\"><properties><property name=\"kind\" value=\"plain\"/><property name=\"theme\" value=\"grass\"/>"
                + "<property name=\"variant\" value=\"flowers\"/></properties></tile></tileset>");
        assertEquals(1, MapConverter.readTileset(tsx).plain().get("grass"), "gid 1, not the flowers variant (gid 6)");
    }

    @Test
    void refusesWhenThePathsDontMatchTheOldRoads() {
        // The road tiles are on row 4, but a path named "airRoad" counts as a flight lane: no road from paths.
        assertThrows(IllegalStateException.class, () -> MapConverter.convert(oldMap(120, 94, "airRoad"), tileset()));
    }
}
