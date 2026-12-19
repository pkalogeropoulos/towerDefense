package io.github.pkalogerop.towerDefense;

import com.badlogic.gdx.Game;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Screen;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureAtlas;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.graphics.profiling.GLProfiler;
import io.github.pkalogerop.towerDefense.art.SpriteManifest;
import io.github.pkalogerop.towerDefense.art.Sprites;
import io.github.pkalogerop.towerDefense.audio.SoundBank;
import io.github.pkalogerop.towerDefense.data.ContentLoader;
import io.github.pkalogerop.towerDefense.data.GameContent;
import io.github.pkalogerop.towerDefense.save.PreferencesStore;
import io.github.pkalogerop.towerDefense.save.Progress;
import io.github.pkalogerop.towerDefense.save.Settings;
import io.github.pkalogerop.towerDefense.screens.MainMenuScreen;
import io.github.pkalogerop.towerDefense.ui.UiSkin;

/**
 * Entry point shared by all platforms. Owns the resources every screen needs.
 *
 * <p>SpriteBatch, ShapeRenderer and the skin (fonts, UI textures) hold GPU memory, which the Java garbage
 * collector does NOT free. So we create them once here, let screens borrow them, and dispose them once in
 * {@link #dispose()}.
 */
public class TowerDefenseGame extends Game {

    /** Virtual world size. The game always "thinks" in these units, whatever the window size. */
    public static final float WORLD_WIDTH = 1280;
    public static final float WORLD_HEIGHT = 720;

    /** Map layout: 20 x 10 tiles of 64 units = 1280 x 640. The 80 units above it are for the HUD. */
    public static final int TILE_SIZE = 64;
    public static final int MAP_COLS = 20;
    public static final int MAP_ROWS = 10;
    /**
     * Development switch: every level can be played without winning the previous one. Set it back to false
     * before release (see IDEAS.md).
     */
    public static final boolean UNLOCK_ALL_LEVELS = true;

    /** All sprites, packed by the Gradle task packTextures from assets-raw/sprites. */
    public static final String ATLAS_FILE = "atlas/sprites.atlas";

    /** Unique prefix for this game's saved files (Preferences are shared by all libGDX apps of a user). */
    private static final String SAVE_PREFIX = "io.github.pkalogerop.towerDefense.";

    /** Draws textures and text. */
    public SpriteBatch batch;
    /** Draws lines, rectangles and circles. Good for debug views and placeholders. */
    public ShapeRenderer shapes;
    /** UI styles and fonts, shared by every screen's Scene2D stage. */
    public UiSkin skin;
    /** Tower and enemy types from the JSON data files. Replaced when the data is reloaded (F5 in game). */
    public GameContent content;
    /** Sound effects, shared by all screens. */
    public SoundBank sounds;
    /**
     * Counts OpenGL work per frame (draw calls, texture switches). Only enabled while the F3 overlay is on,
     * because counting every GL call costs a little performance itself.
     */
    public GLProfiler profiler;
    /** Player settings (volume, fullscreen, ...), saved to Preferences. */
    public Settings settings;
    /** Unlocked levels and stars, saved to Preferences. */
    public Progress progress;
    /**
     * Every sprite image in one texture (assets/atlas, built by packTextures), loaded once for the whole game:
     * the battle, the title screen backdrop and the level previews all draw from it.
     */
    public TextureAtlas atlas;
    /** Towers, enemies, decorations and effects by name: 3D-rendered sprites and plain images (see Sprites). */
    public Sprites sprites;

    @Override
    public void create() {
        batch = new SpriteBatch();
        shapes = new ShapeRenderer();
        skin = new UiSkin();
        atlas = new TextureAtlas(ATLAS_FILE);
        sprites = new Sprites(atlas, SpriteManifest.load(Gdx.files.internal(SpriteManifest.FILE)));
        content = ContentLoader.loadContent(); // invalid data stops the game here, with a precise message
        sounds = new SoundBank();
        profiler = new GLProfiler(Gdx.graphics);
        settings = new Settings(new PreferencesStore(SAVE_PREFIX + "settings"));
        progress = new Progress(new PreferencesStore(SAVE_PREFIX + "progress"), content.levels(), UNLOCK_ALL_LEVELS);
        sounds.setMasterVolume(settings.volume());
        applyDisplayMode();
        setScreen(new MainMenuScreen(this));
    }

    /** Fullscreen at the monitor's current resolution, or a 1280x720 window, as the settings say. */
    public void applyDisplayMode() {
        if (settings.fullscreen()) {
            if (!Gdx.graphics.isFullscreen()) Gdx.graphics.setFullscreenMode(Gdx.graphics.getDisplayMode());
        } else if (Gdx.graphics.isFullscreen()) {
            Gdx.graphics.setWindowedMode((int) WORLD_WIDTH, (int) WORLD_HEIGHT);
        }
    }

    /**
     * Switches screens and disposes the old one, so screens never leak their own resources.
     * (Game.setScreen only calls hide() on the old screen, not dispose().)
     *
     * <p>We usually call this from inside the old screen (a button listener or a key handler), i.e. in the
     * middle of its frame. So the dispose is postponed with postRunnable() until the current frame has finished.
     */
    public void changeScreen(Screen next) {
        Screen old = getScreen();
        setScreen(next);
        if (old != null) Gdx.app.postRunnable(old::dispose);
    }

    @Override
    public void dispose() {
        super.dispose(); // hides the current screen
        if (getScreen() != null) getScreen().dispose();
        batch.dispose();
        shapes.dispose();
        skin.dispose();
        sounds.dispose();
        atlas.dispose();
    }
}
