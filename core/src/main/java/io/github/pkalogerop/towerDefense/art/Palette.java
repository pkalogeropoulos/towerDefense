package io.github.pkalogerop.towerDefense.art;

import com.badlogic.gdx.graphics.Color;

/**
 * The "meadow" colours, shared by everything the game draws itself (range circles, health bars, road marks,
 * lightning, and later the UI), so it matches the 3D-rendered sprites (assets-src/render.json, style
 * "meadow"). Never modify these instances: copy them ({@code new Color(Palette.CREAM)}) to change one.
 */
public final class Palette {

    /** The sprites' outline colour: deep navy. */
    public static final Color NAVY = new Color(0x1b2033ff);
    /** Warm ivory: the towers' stone, the main light colour. */
    public static final Color CREAM = new Color(0xfff4dcff);
    /** The Gun tower's accent: warnings, exits, "can't". */
    public static final Color CORAL = new Color(0xef6f5eff);
    /** Golden yellow: selection, gold, half health. */
    public static final Color GOLD = new Color(0xffd166ff);
    /** Fresh green: full health. */
    public static final Color GREEN = new Color(0x8fd16aff);
    /** The Tesla tower's violet: electricity. */
    public static final Color VIOLET = new Color(0x8a7cf0ff);
    /** Dark slate: empty parts of bars. */
    public static final Color SLATE = new Color(0x2e3440ff);

    /** Health above this share is shown green, above {@link #HEALTH_LOW} gold, below it coral. */
    public static final float HEALTH_HIGH = 0.6f, HEALTH_LOW = 0.3f;

    private Palette() {
    }

    /** Health bar colour for the share of health left (1 = full). */
    public static Color health(float share) {
        return share > HEALTH_HIGH ? GREEN : share > HEALTH_LOW ? GOLD : CORAL;
    }
}
