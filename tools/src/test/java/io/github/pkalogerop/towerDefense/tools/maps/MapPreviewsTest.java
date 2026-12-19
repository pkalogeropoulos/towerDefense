package io.github.pkalogerop.towerDefense.tools.maps;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.awt.image.BufferedImage;
import org.junit.jupiter.api.Test;

class MapPreviewsTest {

    /** A tileset of three 8 px tiles in one row, Tiled-style margin 1 and spacing 2: red, green, blue. */
    private static MapPreviews.Tileset tileset() {
        int tile = 8, margin = 1, spacing = 2;
        BufferedImage img = new BufferedImage(margin * 2 + 3 * tile + 2 * spacing, tile + 2 * margin, BufferedImage.TYPE_INT_ARGB);
        int[] colours = {0xFFFF0000, 0xFF00FF00, 0xFF0000FF};
        for (int t = 0; t < 3; t++) {
            for (int y = 0; y < tile; y++) {
                for (int x = 0; x < tile; x++) img.setRGB(margin + t * (tile + spacing) + x, margin + y, colours[t]);
            }
        }
        return new MapPreviews.Tileset(img, tile, margin, spacing, 3);
    }

    @Test
    void readsTilesAroundTheMarginAndSpacing() {
        MapPreviews.Tileset t = tileset();
        assertEquals(0xFF00FF00, t.tile(2).getRGB(0, 0), "gid 2 = the second tile");
        assertEquals(0xFF0000FF, t.tile(3).getRGB(7, 7));
    }

    @Test
    void drawsTheGroundAndThenTheDecorationsAtTheRequestedWidth() {
        StringBuilder ground = new StringBuilder(), decor = new StringBuilder();
        for (int i = 0; i < 200; i++) {
            String sep = i == 199 ? "" : ",";
            ground.append(i < 20 ? 2 : 1).append(sep); // top row green, the rest red
            decor.append(i == 199 ? 3 : 0).append(sep); // a blue decoration bottom right
        }
        String xml = "<map><layer name=\"ground\"><data encoding=\"csv\">" + ground + "</data></layer>"
                + "<layer name=\"decor\"><data encoding=\"csv\">" + decor + "</data></layer></map>";
        BufferedImage img = MapPreviews.preview(xml, tileset(), 200);
        assertEquals(200, img.getWidth());
        assertEquals(100, img.getHeight(), "maps are twice as wide as high");
        assertEquals(0xFF00FF00, img.getRGB(5, 5), "the top row");
        assertEquals(0xFFFF0000, img.getRGB(5, 50));
        assertEquals(0xFF0000FF, img.getRGB(195, 95), "the decoration on top of the ground");
    }
}
