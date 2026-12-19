package io.github.pkalogerop.towerDefense.tools.maps;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reading and replacing the CSV tile layers of a Tiled map (.tmx) as plain text, so a tool can change tiles
 * while leaving everything else in the file exactly as it was (paths, properties, formatting).
 */
final class TmxLayers {

    /** Our maps: 20 x 10 tiles. */
    static final int COLS = 20, ROWS = 10;

    private static final Pattern LAYER = Pattern.compile(
            "(<layer[^>]*name=\"(\\w+)\"[^>]*>\\s*<data encoding=\"csv\">)(.*?)(</data>)", Pattern.DOTALL);

    private TmxLayers() {
    }

    static boolean has(String xml, String name) {
        Matcher m = LAYER.matcher(xml);
        while (m.find()) if (m.group(2).equals(name)) return true;
        return false;
    }

    /** A CSV tile layer as [row][col], rows from the top (as in Tiled); 0 = empty. */
    static int[][] read(String xml, String name) {
        Matcher m = LAYER.matcher(xml);
        while (m.find()) {
            if (!m.group(2).equals(name)) continue;
            String[] cells = m.group(3).replace("\n", "").replace("\r", "").trim().split(",");
            int[][] grid = new int[ROWS][COLS];
            for (int i = 0; i < ROWS * COLS; i++) grid[i / COLS][i % COLS] = Integer.parseInt(cells[i].trim());
            return grid;
        }
        throw new IllegalArgumentException("no tile layer '" + name + "'");
    }

    /** The map text with that layer's tiles replaced by {@code grid} ([row][col], rows from the top). */
    static String replace(String xml, String name, int[][] grid) {
        Matcher m = LAYER.matcher(xml);
        while (m.find()) {
            if (!m.group(2).equals(name)) continue;
            StringBuilder csv = new StringBuilder("\n");
            for (int r = 0; r < ROWS; r++) {
                for (int c = 0; c < COLS; c++) {
                    csv.append(grid[r][c]);
                    if (r < ROWS - 1 || c < COLS - 1) csv.append(',');
                }
                csv.append('\n');
            }
            return xml.substring(0, m.start(3)) + csv + xml.substring(m.end(3));
        }
        throw new IllegalArgumentException("no tile layer '" + name + "'");
    }
}
