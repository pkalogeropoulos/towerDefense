package io.github.pkalogerop.towerDefense.tools.sprites;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.List;
import org.junit.jupiter.api.Test;

class TilesetBuilderTest {

    private static final int GRASS = 0x8CB369, ROAD = 0xE4C590;

    /** A 64 x 64 grass tile with road bands from the centre to the given edges ("NESW"). */
    private static BufferedImage tile(String edges) {
        BufferedImage img = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setColor(new Color(GRASS));
        g.fillRect(0, 0, 64, 64);
        g.setColor(new Color(ROAD));
        g.fillRect(12, 12, 40, 40); // the middle
        if (edges.contains("N")) g.fillRect(12, 0, 40, 32);
        if (edges.contains("E")) g.fillRect(32, 12, 32, 40);
        if (edges.contains("S")) g.fillRect(12, 32, 40, 32);
        if (edges.contains("W")) g.fillRect(0, 12, 32, 40);
        g.dispose();
        return img;
    }

    @Test
    void measuresWhichEdgesTheRoadTouches() {
        for (String edges : List.of("NS", "EW", "ES", "NSW", "NESW", "W")) {
            assertEquals(edges, TilesetBuilder.roadEdges(tile(edges), GRASS, ROAD));
        }
        assertEquals("", TilesetBuilder.roadEdges(tile(""), GRASS, ROAD), "a road that touches no edge");
    }

    @Test
    void everyTileIsSurroundedByCopiesOfItsOwnEdge() {
        BufferedImage red = tile(""), blue = tile("NESW");
        BufferedImage sheet = TilesetBuilder.sheet(List.of(
                new TilesetBuilder.Tile(red, "plain", "grass", "", "", ""),
                new TilesetBuilder.Tile(blue, "road", "grass", "NESW", "", "")), 2);
        int e = TilesetBuilder.EXTRUDE, cell = 64 + 2 * e;
        assertEquals(2 * cell, sheet.getWidth());
        assertEquals(red.getRGB(0, 0), sheet.getRGB(0, 0), "the corner repeats into the margin");
        assertEquals(red.getRGB(63, 30), sheet.getRGB(e + 64 + e - 1, e + 30), "the right edge repeats to the right");
        assertEquals(blue.getRGB(0, 30), sheet.getRGB(cell, e + 30), "the next tile starts with its own edge");
    }

    @Test
    void writesTiledPropertiesForEveryTile() {
        BufferedImage img = tile("");
        List<TilesetBuilder.Tile> tiles = List.of(
                new TilesetBuilder.Tile(img, "plain", "grass", "", "", ""),
                new TilesetBuilder.Tile(img, "road", "grass", "NS", "", ""),
                new TilesetBuilder.Tile(img, "decor", "", "", "tree_large", "deco_tree_large"));
        String tsx = TilesetBuilder.tsx("meadow", tiles, 8, new BufferedImage(512, 64, BufferedImage.TYPE_INT_ARGB), "meadow.png", 128);
        assertTrue(tsx.contains("tilecount=\"3\" columns=\"8\""));
        assertTrue(tsx.contains("tilewidth=\"128\" tileheight=\"128\" spacing=\"8\" margin=\"4\""), "hi-res tiles, extruded");
        assertTrue(tsx.contains("tilerendersize=\"grid\""), "Tiled draws them at the map's grid size");
        assertTrue(tsx.contains("<image source=\"meadow.png\" width=\"512\" height=\"64\"/>"));
        assertTrue(tsx.contains("<property name=\"buildable\" type=\"bool\" value=\"true\"/>"), "plain ground is buildable");
        assertEquals(1, tsx.split("buildable", -1).length - 1, "only plain ground is buildable");
        assertTrue(tsx.contains("<property name=\"roads\" value=\"NS\"/>"));
        assertTrue(tsx.contains("<property name=\"sprite\" value=\"deco_tree_large\"/>"));
    }
}
