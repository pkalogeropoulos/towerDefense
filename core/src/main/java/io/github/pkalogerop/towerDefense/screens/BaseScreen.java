package io.github.pkalogerop.towerDefense.screens;

import com.badlogic.gdx.ScreenAdapter;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer.ShapeType;
import com.badlogic.gdx.utils.ScreenUtils;
import com.badlogic.gdx.utils.viewport.FitViewport;
import com.badlogic.gdx.utils.viewport.Viewport;
import io.github.pkalogerop.towerDefense.TowerDefenseGame;

/**
 * Common parent for all our screens.
 *
 * <p>Each frame, libGDX calls {@link #render(float)}. We split it into:
 * <ul>
 *   <li>{@link #update(float)}: game logic and input (no drawing)</li>
 *   <li>{@link #draw()}: rendering only (no game state changes)</li>
 * </ul>
 * Keeping the two apart makes the logic testable and the drawing simple.
 */
public abstract class BaseScreen extends ScreenAdapter {

    protected final TowerDefenseGame game;
    /** Decides which part of the world is visible. */
    protected final OrthographicCamera camera;
    /**
     * Maps our 1280x720 virtual world onto the real window. FitViewport keeps the aspect ratio and
     * adds black bars (letterboxing) when the window's ratio differs.
     */
    protected final Viewport viewport;

    /** Longest time step the game logic is allowed to take in one frame (seconds). */
    private static final float MAX_DELTA = 0.05f;

    private final Color background = new Color(0.10f, 0.12f, 0.15f, 1f);

    protected BaseScreen(TowerDefenseGame game) {
        this.game = game;
        this.camera = new OrthographicCamera();
        this.viewport = new FitViewport(TowerDefenseGame.WORLD_WIDTH, TowerDefenseGame.WORLD_HEIGHT, camera);
        // Apply once now so the camera is valid before the first resize() call.
        this.viewport.update((int) TowerDefenseGame.WORLD_WIDTH, (int) TowerDefenseGame.WORLD_HEIGHT, true);
    }

    /** Game logic for this frame. {@code delta} = seconds since last frame (about 0.016 at 60 FPS). */
    protected abstract void update(float delta);

    /** Draw this frame. Called right after {@link #update(float)}. */
    protected abstract void draw();

    @Override
    public final void render(float delta) {
        // 1. Clear the whole window (this also paints the letterbox bars).
        ScreenUtils.clear(Color.BLACK);
        // 2. Restrict drawing to the viewport area and update the camera.
        viewport.apply();
        // 3. Tell our renderers to draw in WORLD units, not window pixels.
        game.batch.setProjectionMatrix(camera.combined);
        game.shapes.setProjectionMatrix(camera.combined);
        // 4. Paint the game background inside the viewport only.
        paintBackground();

        // Cap delta: while the window is dragged or the PC hiccups, a frame can take 0.5 s or more.
        // Without the cap, enemies would jump far ahead in one step. The game slows down a little instead.
        update(Math.min(delta, MAX_DELTA));
        draw();
    }

    private void paintBackground() {
        game.shapes.begin(ShapeType.Filled);
        game.shapes.setColor(background);
        game.shapes.rect(0, 0, TowerDefenseGame.WORLD_WIDTH, TowerDefenseGame.WORLD_HEIGHT);
        game.shapes.end();
    }

    @Override
    public void resize(int width, int height) {
        // Minimized windows report 0x0; skip that to avoid a broken viewport.
        if (width <= 0 || height <= 0) return;
        // true = center the camera on the world, so (0,0) is the bottom-left corner of the map.
        viewport.update(width, height, true);
    }
}
