package io.github.pkalogerop.towerDefense.screens;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.InputMultiplexer;
import com.badlogic.gdx.InputProcessor;
import com.badlogic.gdx.ScreenAdapter;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer.ShapeType;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.ui.Button;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import io.github.pkalogerop.towerDefense.audio.SoundBank;
import com.badlogic.gdx.utils.ScreenUtils;
import com.badlogic.gdx.utils.viewport.FitViewport;
import com.badlogic.gdx.utils.viewport.Viewport;
import io.github.pkalogerop.towerDefense.TowerDefenseGame;

/**
 * Common parent for all our screens.
 *
 * <p>Each frame, libGDX calls {@link #render(float)}. We split it into:
 * <ul>
 *   <li>{@link #update(float)}: game logic (no drawing)</li>
 *   <li>{@link #draw()}: rendering of the game world (no game state changes)</li>
 *   <li>then the {@link #stage} (Scene2D UI) is updated and drawn on top of everything</li>
 * </ul>
 *
 * <p>Input is event-driven: an {@link InputMultiplexer} offers every click/key first to the stage
 * (buttons, panels) and only if the UI didn't handle it, to the screen's own {@link #screenInput()}.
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
    /**
     * Scene2D UI layer. It shares our viewport (so UI coordinates = world units, 1280x720) and our
     * SpriteBatch (so it doesn't create, or dispose, a batch of its own).
     */
    protected final Stage stage;

    /** Longest time step the game logic is allowed to take in one frame (seconds). */
    private static final float MAX_DELTA = 0.05f;

    private final Color background = new Color(0.10f, 0.12f, 0.15f, 1f);

    protected BaseScreen(TowerDefenseGame game) {
        this.game = game;
        this.camera = new OrthographicCamera();
        this.viewport = new FitViewport(TowerDefenseGame.WORLD_WIDTH, TowerDefenseGame.WORLD_HEIGHT, camera);
        // Apply once now so the camera is valid before the first resize() call.
        this.viewport.update((int) TowerDefenseGame.WORLD_WIDTH, (int) TowerDefenseGame.WORLD_HEIGHT, true);
        this.stage = new Stage(viewport, game.batch);

        // One listener for EVERY button on this screen: Scene2D events "bubble" up from the clicked actor
        // through its parents to the root, so the root sees all of them.
        stage.getRoot().addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                if (actor instanceof Button) game.sounds.playPlain(SoundBank.Sfx.CLICK);
            }
        });
    }

    /** Game logic for this frame. {@code delta} = seconds since last frame (about 0.016 at 60 FPS). */
    protected abstract void update(float delta);

    /** Draw the game world for this frame. Called right after {@link #update(float)}; the UI comes after. */
    protected abstract void draw();

    /** Input for this screen that the UI did not consume (map clicks, keyboard shortcuts). Null = none. */
    protected InputProcessor screenInput() {
        return null;
    }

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
        float dt = Math.min(delta, MAX_DELTA);
        update(dt);
        draw();

        // 5. UI on top: act() runs actor logic/animations, draw() renders them.
        stage.act(dt);
        stage.draw();

        afterFrame();
    }

    /** Called after everything was drawn (e.g. to read and reset the GL profiler). Default: nothing. */
    protected void afterFrame() {
    }

    private void paintBackground() {
        game.shapes.begin(ShapeType.Filled);
        game.shapes.setColor(background);
        game.shapes.rect(0, 0, TowerDefenseGame.WORLD_WIDTH, TowerDefenseGame.WORLD_HEIGHT);
        game.shapes.end();
    }

    /** Called when this screen becomes the current one: route input to it. */
    @Override
    public void show() {
        InputProcessor own = screenInput();
        Gdx.input.setInputProcessor(own == null ? stage : new InputMultiplexer(stage, own));
    }

    /** Called when another screen replaces this one: stop receiving input. */
    @Override
    public void hide() {
        Gdx.input.setInputProcessor(null);
    }

    @Override
    public void resize(int width, int height) {
        // Minimized windows report 0x0; skip that to avoid a broken viewport.
        if (width <= 0 || height <= 0) return;
        // true = center the camera on the world, so (0,0) is the bottom-left corner of the map.
        viewport.update(width, height, true);
    }

    /** Subclasses that override this must call {@code super.dispose()}. */
    @Override
    public void dispose() {
        stage.dispose(); // doesn't dispose game.batch: we passed it in, so the stage doesn't own it
    }
}
