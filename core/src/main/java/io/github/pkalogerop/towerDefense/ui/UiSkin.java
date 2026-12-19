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
 * drawable "panel" for backgrounds; label "title-shadow" (navy, for a drop shadow behind the title).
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

    // The meadow palette (see art.Palette): warm cream text on deep navy panels, coral, gold and teal accents.
    public static final Color TEXT = new Color(0xfff4dcff);
    public static final Color TEXT_DIM = new Color(0xc2b9a6ff);
    public static final Color GOLD = new Color(0xffd166ff);
    public static final Color LIVES = new Color(0xef6f5eff);
    public static final Color WARNING = new Color(0xff9a7aff);
    public static final Color STAR_EMPTY = new Color(0x3a4256ff);
    /** Dark text, for light (gold) backgrounds. */
    public static final Color TEXT_DARK = new Color(0x1b2033ff);

    /**
     * Panels and buttons are drawn this many times bigger than their game size and shrunk (with mipmaps): smooth
     * rounded corners at any window size, sharp on big screens.
     */
    private static final int BOX_SCALE = 4;
    /** Rounded box geometry in game units: corner radius, outline, the darker "lip" under buttons, nine-patch edge. */
    private static final int BOX_RADIUS = 5, BOX_OUTLINE = 2, BOX_LIP = 2, BOX_EDGE = 7, BOX_SIZE = 20;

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

        // Backgrounds: rounded boxes with a thick navy outline (like the sprites' ink), as stretchable 9-patches.
        Color navy = rgba(0x1b2033ff);
        add("panel", box("panel", rgba(0x1b2033f8), rgba(0x4a5578ff), null), Drawable.class); // nearly opaque: dialogs over menus stay clean
        // Main buttons: coral "toy" buttons with a darker lip below; pressed = the lip is gone (pushed in).
        Drawable up = box("btn-up", rgba(0xef6f5eff), navy, rgba(0xc4533fff));
        Drawable over = box("btn-over", rgba(0xf7866fff), navy, rgba(0xcc5c48ff));
        Drawable down = box("btn-down", rgba(0xd95f4eff), navy, null);
        Drawable disabled = box("btn-disabled", rgba(0x3a4256ff), navy, rgba(0x2e3447ff));
        Drawable checked = box("btn-checked", rgba(0x2a9d8fff), navy, rgba(0x1f7a6fff));
        // Small buttons (HUD, shop cards, tower panel): slate, so they don't shout over the game.
        Drawable smallUp = box("small-up", rgba(0x39425fff), navy, rgba(0x2a314aff));
        Drawable smallOver = box("small-over", rgba(0x47527aff), navy, rgba(0x343d5cff));
        Drawable smallDown = box("small-down", rgba(0x2f3754ff), navy, null);

        add("default", new LabelStyle(medium, TEXT));
        add("small", new LabelStyle(small, TEXT_DIM));
        add("title", new LabelStyle(large, TEXT));
        add("title-shadow", new LabelStyle(large, navy));
        add("heading", new LabelStyle(heading, TEXT));

        add("default", buttonStyle(medium, up, over, down, disabled, null));
        add("small", buttonStyle(small, smallUp, smallOver, smallDown, disabled, null));
        add("toggle", buttonStyle(medium, up, over, down, disabled, checked));
        add("toggle-small", buttonStyle(small, smallUp, smallOver, smallDown, disabled, checked));

        // Slider: a slate track and a gold knob. Fixed minimum sizes: the boxes have none of their own.
        Drawable track = box("slider-track", rgba(0x2a314aff), navy, null);
        track.setMinHeight(10);
        track.setTopHeight(0);
        track.setBottomHeight(0);
        Drawable knob = box("slider-knob", rgba(0xffd166ff), navy, rgba(0xd9a93fff));
        knob.setMinWidth(18);
        knob.setMinHeight(28);
        add("default-horizontal", new SliderStyle(track, knob));

        // Check box: an empty slate box, or a teal one when checked.
        Drawable boxOff = box("check-off", rgba(0x2a314aff), navy, null);
        Drawable boxOn = box("check-on", rgba(0x2a9d8fff), navy, rgba(0x1f7a6fff));
        for (Drawable d : new Drawable[] {boxOff, boxOn}) {
            d.setMinWidth(24);
            d.setMinHeight(24);
        }
        add("default", new CheckBoxStyle(boxOff, boxOn, medium, TEXT));

        add("star", starDrawable(), Drawable.class);
        add("icon-coin", icon("icon-coin", UiSkin::drawCoin), Drawable.class);
        add("icon-heart", icon("icon-heart", UiSkin::drawHeart), Drawable.class);
        add("icon-arrow-right", icon("icon-arrow-right", (p, px) -> drawArrow(p, px, true)), Drawable.class);
        add("icon-arrow-left", icon("icon-arrow-left", (p, px) -> drawArrow(p, px, false)), Drawable.class);
    }

    /** Icon size in game units; drawn {@link #BOX_SCALE} times bigger with mipmaps, like the boxes. */
    private static final int ICON_SIZE = 22;

    /** An icon drawn in code on a {@code ICON_SIZE * BOX_SCALE} square pixmap. */
    private Drawable icon(String name, java.util.function.BiConsumer<Pixmap, Integer> draw) {
        int px = ICON_SIZE * BOX_SCALE;
        Pixmap pixmap = new Pixmap(px, px, Pixmap.Format.RGBA8888);
        pixmap.setBlending(Pixmap.Blending.None);
        draw.accept(pixmap, px);
        Texture texture = new Texture(pixmap, true);
        texture.setFilter(Texture.TextureFilter.MipMapLinearLinear, Texture.TextureFilter.Linear);
        pixmap.dispose();
        add(name + "-texture", texture);
        TextureRegionDrawable d = new TextureRegionDrawable(new TextureRegion(texture));
        d.setMinSize(ICON_SIZE, ICON_SIZE);
        return d;
    }

    /** A gold coin: navy rim, gold face, a darker inner ring and a shine. */
    private static void drawCoin(Pixmap p, Integer px) {
        int c = px / 2, k = BOX_SCALE;
        p.setColor(rgba(0x1b2033ff));
        p.fillCircle(c, c, c - 1);
        p.setColor(rgba(0xd9a93fff));
        p.fillCircle(c, c, c - 1 - 2 * k);
        p.setColor(rgba(0xffd166ff));
        p.fillCircle(c, c - k, c - 1 - 3 * k);
        p.setColor(rgba(0xd9a93fff));
        p.fillCircle(c, c - k, c - 1 - 6 * k);
        p.setColor(rgba(0xffd166ff));
        p.fillCircle(c, c - k, c - 1 - 7 * k);
        p.setColor(rgba(0xfff4dcff));
        p.fillCircle(c - 3 * k, c - 4 * k, k + k / 2);
    }

    /** A cream arrow (a fat triangle) pointing right or left; the font has no arrow glyphs. */
    private static void drawArrow(Pixmap p, Integer px, boolean right) {
        int m = px / 5, tip = right ? px - m : m, back = right ? m + px / 10 : px - m - px / 10;
        p.setColor(rgba(0xfff4dcff));
        p.fillTriangle(back, m, back, px - m, tip, px / 2);
    }

    /** A coral heart with a navy outline: two circles and a triangle, drawn big (outline) then smaller (fill). */
    private static void drawHeart(Pixmap p, Integer px) {
        int k = BOX_SCALE;
        heart(p, px, 0, rgba(0x1b2033ff));
        heart(p, px, 2 * k, rgba(0xef6f5eff));
        p.setColor(rgba(0xfff4dcff));
        p.fillCircle(px / 2 - 4 * k, px / 3, k + k / 2);
    }

    private static void heart(Pixmap p, int px, int inset, Color color) {
        p.setColor(color);
        int r = px / 4 - inset / 2 + px / 40, cy = px * 3 / 8;
        p.fillCircle(px / 2 - px / 4 + px / 40, cy, r);
        p.fillCircle(px / 2 + px / 4 - px / 40, cy, r);
        p.fillTriangle(inset + px / 40, cy + px / 16, px - inset - px / 40, cy + px / 16, px / 2, px - inset - 2);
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
     * A rounded box: a {@code border} outline around a {@code fill} centre, with an optional darker {@code lip}
     * along the bottom (a "toy button" edge), wrapped in a NinePatch that keeps the corners while stretching the
     * middle to any size. Drawn {@link #BOX_SCALE} times bigger with mipmaps, then shown at game size.
     */
    private Drawable box(String name, Color fill, Color border, Color lip) {
        int k = BOX_SCALE, size = BOX_SIZE * k, r = BOX_RADIUS * k, b = BOX_OUTLINE * k, l = BOX_LIP * k;
        Pixmap pixmap = new Pixmap(size, size, Pixmap.Format.RGBA8888);
        pixmap.setBlending(Pixmap.Blending.None); // translucent fills replace what's below instead of mixing
        roundRect(pixmap, 0, 0, size, size, r, border);
        int inner = size - 2 * b;
        if (lip != null) {
            roundRect(pixmap, b, b, inner, inner, r - b, lip);
            roundRect(pixmap, b, b, inner, inner - l, r - b, fill); // the lip shows below the fill
        } else {
            roundRect(pixmap, b, b, inner, inner, r - b, fill);
        }
        Texture texture = new Texture(pixmap, true); // with mipmaps: clean when shrunk
        texture.setFilter(Texture.TextureFilter.MipMapLinearLinear, Texture.TextureFilter.Linear);
        pixmap.dispose(); // the texture has its own copy on the GPU
        add(name + "-texture", texture); // registered so Skin.dispose() frees it

        int edge = BOX_EDGE * k;
        NinePatch patch = new NinePatch(texture, edge, edge, edge, edge);
        patch.scale(1f / k, 1f / k); // corners at game size
        NinePatchDrawable drawable = new NinePatchDrawable(patch);
        // Inner padding: space between the border and the content (text) of buttons and panels.
        drawable.setLeftWidth(10);
        drawable.setRightWidth(10);
        drawable.setTopHeight(6);
        drawable.setBottomHeight(6 + (lip != null ? BOX_LIP : 0));
        return drawable;
    }

    /** Fills a rectangle with rounded corners of radius {@code r} (Pixmap coordinates: y grows downward). */
    private static void roundRect(Pixmap p, int x, int y, int w, int h, int r, Color c) {
        p.setColor(c);
        p.fillRectangle(x + r, y, w - 2 * r, h);
        p.fillRectangle(x, y + r, w, h - 2 * r);
        p.fillCircle(x + r, y + r, r);
        p.fillCircle(x + w - r - 1, y + r, r);
        p.fillCircle(x + r, y + h - r - 1, r);
        p.fillCircle(x + w - r - 1, y + h - r - 1, r);
    }

    private static TextButtonStyle buttonStyle(BitmapFont font, Drawable up, Drawable over, Drawable down,
                                               Drawable disabled, Drawable checked) {
        TextButtonStyle style = new TextButtonStyle(up, down, checked, font);
        style.over = over;
        style.disabled = disabled;
        style.fontColor = TEXT;
        style.disabledFontColor = TEXT_DIM;
        style.downFontColor = TEXT;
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
