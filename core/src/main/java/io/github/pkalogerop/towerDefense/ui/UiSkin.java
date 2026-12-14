package io.github.pkalogerop.towerDefense.ui;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.NinePatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.graphics.g2d.freetype.FreeTypeFontGenerator;
import com.badlogic.gdx.graphics.g2d.freetype.FreeTypeFontGenerator.FreeTypeFontParameter;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.ui.CheckBox.CheckBoxStyle;
import com.badlogic.gdx.scenes.scene2d.ui.Image;
import com.badlogic.gdx.scenes.scene2d.ui.Label.LabelStyle;
import com.badlogic.gdx.scenes.scene2d.ui.Slider.SliderStyle;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.Skin;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton.TextButtonStyle;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import com.badlogic.gdx.scenes.scene2d.utils.NinePatchDrawable;
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable;

/**
 * The UI "style sheet": fonts, backgrounds and widget styles, looked up by name, e.g.
 * {@code new TextButton("Play", skin)} uses the style named "default".
 *
 * <p>Skins usually come from a JSON file plus an image atlas. We build this one in code so no extra
 * asset pack is needed. Screens only refer to style NAMES, so a nicer skin can replace this later
 * without touching them.
 *
 * <p>Style names: labels "default", "small", "title", "heading"; buttons "default", "small", and "toggle"
 * (shows a "checked" state, used by the tower shop); slider "default-horizontal"; check box "default";
 * drawable "panel" for backgrounds.
 *
 * <p>{@link Skin#dispose()} disposes every Disposable we {@code add()}: fonts and textures.
 */
public class UiSkin extends Skin {

    public static final String FONT_FILE = "fonts/kenney_future.ttf";

    /**
     * Fonts are rendered at this multiple of their nominal size and drawn scaled down by the same factor.
     * The GPU can't draw a .ttf directly: FreeType renders it into a texture at ONE size. Upscaling that
     * texture (e.g. on a 1440p window, which shows our 720p world at 2x) would blur it; downscaling stays sharp.
     */
    private static final int SUPERSAMPLE = 2;

    public static final Color TEXT = new Color(0.95f, 0.96f, 0.98f, 1f);
    public static final Color TEXT_DIM = new Color(0.62f, 0.68f, 0.75f, 1f);
    public static final Color GOLD = new Color(1f, 0.83f, 0.3f, 1f);
    public static final Color LIVES = new Color(1f, 0.45f, 0.45f, 1f);
    public static final Color WARNING = new Color(1f, 0.55f, 0.45f, 1f);
    public static final Color STAR_EMPTY = new Color(0.25f, 0.29f, 0.35f, 1f);

    public UiSkin() {
        FreeTypeFontGenerator generator = new FreeTypeFontGenerator(Gdx.files.internal(FONT_FILE));
        BitmapFont small = generateFont(generator, 13);
        BitmapFont medium = generateFont(generator, 17);
        BitmapFont large = generateFont(generator, 52);
        BitmapFont heading = generateFont(generator, 28);
        generator.dispose(); // only needed while generating
        add("small", small);
        add("medium", medium);
        add("large", large);
        add("heading", heading);

        // Backgrounds: a filled box with a 1-px border, as a stretchable 9-patch.
        add("panel", box("panel", rgba(0x18202bE6), rgba(0x3d4b5cff)), Drawable.class);
        Drawable up = box("btn-up", rgba(0x2f3e4fff), rgba(0x5a6f86ff));
        Drawable over = box("btn-over", rgba(0x3c5068ff), rgba(0x8fb4d8ff));
        Drawable down = box("btn-down", rgba(0x223040ff), rgba(0x8fb4d8ff));
        Drawable disabled = box("btn-disabled", rgba(0x23282fff), rgba(0x353c45ff));
        Drawable checked = box("btn-checked", rgba(0x2f5a36ff), rgba(0x8fd19aff));

        add("default", new LabelStyle(medium, TEXT));
        add("small", new LabelStyle(small, TEXT_DIM));
        add("title", new LabelStyle(large, TEXT));
        add("heading", new LabelStyle(heading, TEXT));

        add("default", buttonStyle(medium, up, over, down, disabled, null));
        add("small", buttonStyle(small, up, over, down, disabled, null));
        add("toggle", buttonStyle(medium, up, over, down, disabled, checked));
        add("toggle-small", buttonStyle(small, up, over, down, disabled, checked));

        // Slider: a thin track and a knob. Fixed minimum sizes, because the 6x6 boxes have none of their own.
        Drawable track = box("slider-track", rgba(0x223040ff), rgba(0x5a6f86ff));
        track.setMinHeight(8);
        track.setTopHeight(0);
        track.setBottomHeight(0);
        Drawable knob = box("slider-knob", rgba(0x8fb4d8ff), rgba(0xd8e6f3ff));
        knob.setMinWidth(16);
        knob.setMinHeight(28);
        add("default-horizontal", new SliderStyle(track, knob));

        // Check box: an empty box, or a filled green one when checked.
        Drawable boxOff = box("check-off", rgba(0x223040ff), rgba(0x8fb4d8ff));
        Drawable boxOn = box("check-on", rgba(0x4caf5aff), rgba(0x8fd19aff));
        for (Drawable d : new Drawable[] {boxOff, boxOn}) {
            d.setMinWidth(24);
            d.setMinHeight(24);
        }
        add("default", new CheckBoxStyle(boxOff, boxOn, medium, TEXT));

        add("star", starDrawable(), Drawable.class);
    }

    /**
     * A white five-pointed star drawn in code: 10 triangles from the centre, alternating between an outer
     * point and an inner "valley" point. White, so an Image can tint it (gold = earned, grey = not yet).
     */
    private Drawable starDrawable() {
        int size = 64;
        Pixmap pixmap = new Pixmap(size, size, Pixmap.Format.RGBA8888);
        pixmap.setColor(Color.WHITE);
        float cx = size / 2f, cy = size / 2f + 2, outer = size / 2f - 2, inner = outer * 0.45f;
        for (int i = 0; i < 10; i++) {
            float a1 = 90 + i * 36, a2 = 90 + (i + 1) * 36;     // degrees; points every 72, valleys between
            float r1 = i % 2 == 0 ? outer : inner, r2 = i % 2 == 0 ? inner : outer;
            // Pixmap y grows DOWNWARD, hence the minus on sin.
            pixmap.fillTriangle(Math.round(cx), Math.round(cy),
                    Math.round(cx + MathUtils.cosDeg(a1) * r1), Math.round(cy - MathUtils.sinDeg(a1) * r1),
                    Math.round(cx + MathUtils.cosDeg(a2) * r2), Math.round(cy - MathUtils.sinDeg(a2) * r2));
        }
        Texture texture = new Texture(pixmap);
        texture.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        pixmap.dispose();
        add("star-texture", texture);
        return new TextureRegionDrawable(new TextureRegion(texture));
    }

    /** A row of {@code max} stars of {@code size} units, the first {@code earned} gold, the rest grey. */
    public Table stars(int earned, int max, float size) {
        Table row = new Table();
        for (int i = 0; i < max; i++) {
            Image star = new Image(getDrawable("star"));
            star.setColor(i < earned ? GOLD : STAR_EMPTY);
            row.add(star).size(size).pad(0, 3, 0, 3);
        }
        return row;
    }

    private static BitmapFont generateFont(FreeTypeFontGenerator generator, int size) {
        FreeTypeFontParameter p = new FreeTypeFontParameter();
        p.size = size * SUPERSAMPLE;
        // Linear filtering = smooth when scaled; the default (Nearest) would look jagged at our 0.5 scale.
        p.minFilter = Texture.TextureFilter.Linear;
        p.magFilter = Texture.TextureFilter.Linear;
        BitmapFont font = generator.generateFont(p);
        font.getData().setScale(1f / SUPERSAMPLE);
        font.setUseIntegerPositions(false); // with scaling, snapping to whole units would make text jitter
        return font;
    }

    /**
     * Creates a 6x6 texture: a {@code border}-coloured 1-px frame around a {@code fill} centre, wrapped in
     * a NinePatch that keeps the 1-px frame while stretching the centre to any size.
     */
    private Drawable box(String name, Color fill, Color border) {
        Pixmap pixmap = new Pixmap(6, 6, Pixmap.Format.RGBA8888);
        pixmap.setColor(border);
        pixmap.fill();
        pixmap.setColor(fill);
        pixmap.fillRectangle(1, 1, 4, 4);
        Texture texture = new Texture(pixmap);
        pixmap.dispose(); // the texture has its own copy on the GPU
        add(name + "-texture", texture); // registered so Skin.dispose() frees it

        NinePatchDrawable drawable = new NinePatchDrawable(new NinePatch(texture, 2, 2, 2, 2));
        // Inner padding: space between the border and the content (text) of buttons and panels.
        drawable.setLeftWidth(10);
        drawable.setRightWidth(10);
        drawable.setTopHeight(6);
        drawable.setBottomHeight(6);
        return drawable;
    }

    private static TextButtonStyle buttonStyle(BitmapFont font, Drawable up, Drawable over, Drawable down,
                                               Drawable disabled, Drawable checked) {
        TextButtonStyle style = new TextButtonStyle(up, down, checked, font);
        style.over = over;
        style.disabled = disabled;
        style.fontColor = TEXT;
        style.disabledFontColor = TEXT_DIM;
        return style;
    }

    private static Color rgba(long rgba8888) {
        return new Color((int) rgba8888);
    }

    /**
     * Makes clicks on {@code panel} stop there, even on its background between buttons.
     *
     * <p>The Stage only "handles" a click if some listener says so. Without this, a click on a panel's
     * empty area would fall through the InputMultiplexer to the map below and, say, build a tower.
     */
    public static void blockClicksThrough(Actor panel) {
        panel.setTouchable(Touchable.enabled);
        panel.addListener(new InputListener() {
            @Override
            public boolean touchDown(InputEvent event, float x, float y, int pointer, int button) {
                return true; // "handled": the event goes no further
            }
        });
    }
}
