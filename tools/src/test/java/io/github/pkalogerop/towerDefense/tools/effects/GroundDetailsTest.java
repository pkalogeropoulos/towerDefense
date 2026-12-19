package io.github.pkalogerop.towerDefense.tools.effects;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import org.junit.jupiter.api.Test;

class GroundDetailsTest {

    private static BufferedImage plain(int size) {
        BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < size; y++) for (int x = 0; x < size; x++) img.setRGB(x, y, 0xFF8CB369);
        return img;
    }

    @Test
    void detailsNeverTouchTheTileEdgesSoTilesStillJoinSeamlessly() {
        BufferedImage plain = plain(128); // a 2x-resolution tile
        int margin = (int) Math.floor(GroundDetails.MARGIN * 2) - 1;
        for (String name : GroundDetails.names()) {
            for (long seed = 0; seed < 5; seed++) {
                BufferedImage v = GroundDetails.variant(plain, name, seed);
                for (int i = 0; i < 128; i++) {
                    for (int d = 0; d < margin; d++) {
                        assertEquals(plain.getRGB(i, d), v.getRGB(i, d), name + ": top edge changed");
                        assertEquals(plain.getRGB(i, 127 - d), v.getRGB(i, 127 - d), name + ": bottom edge changed");
                        assertEquals(plain.getRGB(d, i), v.getRGB(d, i), name + ": left edge changed");
                        assertEquals(plain.getRGB(127 - d, i), v.getRGB(127 - d, i), name + ": right edge changed");
                    }
                }
            }
        }
    }

    @Test
    void everyVariantAddsSomethingAndTheSeedMovesIt() {
        BufferedImage plain = plain(64);
        for (String name : GroundDetails.names()) {
            BufferedImage v = GroundDetails.variant(plain, name, 1);
            int changed = 0;
            for (int y = 0; y < 64; y++) for (int x = 0; x < 64; x++) if (v.getRGB(x, y) != plain.getRGB(x, y)) changed++;
            assertTrue(changed > 10, name + " should stamp something");
        }
        assertNotEquals(pixels(GroundDetails.variant(plain, "flowers", 1)), pixels(GroundDetails.variant(plain, "flowers", 2)));
        assertThrows(IllegalArgumentException.class, () -> GroundDetails.variant(plain, "lava", 1));
    }

    private static String pixels(BufferedImage img) {
        StringBuilder s = new StringBuilder();
        for (int y = 0; y < img.getHeight(); y++) for (int x = 0; x < img.getWidth(); x++) s.append(img.getRGB(x, y));
        return Integer.toHexString(s.toString().hashCode());
    }
}
