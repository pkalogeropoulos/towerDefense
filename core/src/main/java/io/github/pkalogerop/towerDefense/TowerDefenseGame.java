package io.github.pkalogerop.towerDefense;

import com.badlogic.gdx.Game;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Screen;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.graphics.profiling.GLProfiler;
import io.github.pkalogerop.towerDefense.audio.SoundBank;
import io.github.pkalogerop.towerDefense.data.ContentLoader;
import io.github.pkalogerop.towerDefense.data.GameContent;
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

    /** The level the Play button starts. */
    public static final String FIRST_LEVEL = "data/levels/level1.json";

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

    @Override
    public void create() {
        batch = new SpriteBatch();
        shapes = new ShapeRenderer();
        skin = new UiSkin();
        content = ContentLoader.loadContent(); // invalid data stops the game here, with a precise message
        sounds = new SoundBank();
        profiler = new GLProfiler(Gdx.graphics);
        setScreen(new MainMenuScreen(this));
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
    }
}
