package io.github.pkalogerop.towerDefense.tools.effects;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import java.util.Map;
import org.junit.jupiter.api.Test;

class EffectsGeneratorTest {

    @Test
    void everyEffectTheGameUsesIsDrawnAtItsSize() {
        Map<String, EffectsGenerator.Effect> effects = EffectsGenerator.effects();
        for (String name : new String[] {"fx_flash", "fx_spark", "fx_frost", "fx_scorch", "fx_explosion", "fx_ring",
                "fx_dust", "fx_contrail", "bullet_fear", "bullet_tesla", "net"}) {
            assertTrue(effects.containsKey(name), name);
        }
        assertEquals(64, EffectsGenerator.render(effects.get("fx_explosion")).getWidth());
        assertEquals(16, EffectsGenerator.render(effects.get("fx_contrail")).getWidth());
        assertEquals(48, EffectsGenerator.render(effects.get("net")).getHeight());
        assertEquals(128, EffectsGenerator.render(effects.get("fx_explosion"), 2).getWidth(), "twice the pixels at resolution 2");
    }

    @Test
    void theExplosionIsAnInkedFireballOfAboutThirtyPixelsRadius() {
        BufferedImage img = EffectsGenerator.render(EffectsGenerator.effects().get("fx_explosion"));
        // GameScreen scales it by blast radius / 30: the fire must reach about 30 px from the centre...
        int reached = 0;
        for (int i = 0; i < 72; i++) { // it is lumpy: count the directions in which the fire reaches 27 px
            double a = Math.toRadians(i * 5);
            if ((img.getRGB(32 + (int) Math.round(Math.cos(a) * 27), 32 + (int) Math.round(Math.sin(a) * 27)) >>> 24) > 128) reached++;
        }
        assertTrue(reached > 72 / 3, "fire reaches about 27 px in many directions (" + reached + " of 72)");
        assertEquals(0, img.getRGB(1, 63) >>> 24, "corners stay empty");
        // ...with the sprites' dark navy outline somewhere on its edge, and a pale hot centre.
        boolean outline = false;
        for (int x = 32; x < 64; x++) outline |= isNavy(img.getRGB(x, 32));
        assertTrue(outline, "an inked outline like the 3D sprites");
        int centre = img.getRGB(31, 33);
        assertTrue(((centre >> 16) & 255) > 240 && ((centre >> 8) & 255) > 220, "white-hot centre");
    }

    @Test
    void theFlashBaseSitsWhereTheGameAnchorsIt() {
        BufferedImage img = EffectsGenerator.render(EffectsGenerator.effects().get("fx_flash"));
        // GameScreen puts the point 14 px above the bottom on the barrel's end: the flame starts there...
        assertTrue((img.getRGB(32, 63 - 14) >>> 24) > 200, "flame at its base");
        assertEquals(0, img.getRGB(32, 63 - 2) >>> 24, "nothing far below the base");
        assertTrue((img.getRGB(32, 10) >>> 24) > 100, "and it points up");
    }

    private static boolean isNavy(int argb) {
        int r = (argb >> 16) & 255, g = (argb >> 8) & 255, b = argb & 255;
        return (argb >>> 24) > 150 && r < 80 && g < 80 && b < 100;
    }
}
