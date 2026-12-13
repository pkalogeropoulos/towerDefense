package io.github.pkalogerop.towerDefense;

import com.badlogic.gdx.Game;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Screen;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import io.github.pkalogerop.towerDefense.screens.MainMenuScreen;

/**
 * Entry point shared by all platforms. Owns the resources every screen needs.
 *
 * <p>SpriteBatch, ShapeRenderer and BitmapFont hold GPU memory, which the Java garbage collector
 * does NOT free. So we create them once here, let screens borrow them, and dispose them once in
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

    /** Draws textures and text. */
    public SpriteBatch batch;
    /** Draws lines, rectangles and circles. Good for debug views and placeholders. */
    public ShapeRenderer shapes;
    /** libGDX's built-in font (Arial 15px). We switch to FreeType fonts when we build the HUD. */
    public BitmapFont font;

    @Override
    public void create() {
        batch = new SpriteBatch();
        shapes = new ShapeRenderer();
        font = new BitmapFont();
        setScreen(new MainMenuScreen(this));
    }

    /**
     * Switches screens and disposes the old one, so screens never leak their own resources.
     * (Game.setScreen only calls hide() on the old screen, not dispose().)
     *
     * <p>We usually call this from inside the old screen's update(), i.e. in the middle of its frame.
     * So the dispose is postponed with postRunnable() until the current frame has finished.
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
        font.dispose();
    }
}
