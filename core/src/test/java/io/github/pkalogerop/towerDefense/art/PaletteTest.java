package io.github.pkalogerop.towerDefense.art;

import static org.junit.jupiter.api.Assertions.assertSame;

import org.junit.jupiter.api.Test;

class PaletteTest {

    @Test
    void healthTurnsFromGreenToGoldToCoralAsItRunsOut() {
        assertSame(Palette.GREEN, Palette.health(1f));
        assertSame(Palette.GREEN, Palette.health(0.61f));
        assertSame(Palette.GOLD, Palette.health(0.6f));
        assertSame(Palette.GOLD, Palette.health(0.31f));
        assertSame(Palette.CORAL, Palette.health(0.3f));
        assertSame(Palette.CORAL, Palette.health(0f));
    }
}
