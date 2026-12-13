package io.github.pkalogerop.towerDefense.screens;

import static io.github.pkalogerop.towerDefense.TowerDefenseGame.MAP_COLS;
import static io.github.pkalogerop.towerDefense.TowerDefenseGame.MAP_ROWS;
import static io.github.pkalogerop.towerDefense.TowerDefenseGame.TILE_SIZE;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.InputAdapter;
import com.badlogic.gdx.InputProcessor;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer.ShapeType;
import com.badlogic.gdx.maps.tiled.renderers.OrthogonalTiledMapRenderer;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.actions.Actions;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.utils.Align;
import io.github.pkalogerop.towerDefense.TowerDefenseGame;
import io.github.pkalogerop.towerDefense.ui.GameOverPanel;
import io.github.pkalogerop.towerDefense.ui.Hud;
import io.github.pkalogerop.towerDefense.ui.TowerPanel;
import io.github.pkalogerop.towerDefense.ui.UiSkin;
import io.github.pkalogerop.towerDefense.world.Enemy;
import io.github.pkalogerop.towerDefense.world.EnemyType;
import io.github.pkalogerop.towerDefense.world.GameWorld;
import io.github.pkalogerop.towerDefense.world.Level;
import io.github.pkalogerop.towerDefense.world.Projectile;
import io.github.pkalogerop.towerDefense.world.Tower;
import io.github.pkalogerop.towerDefense.world.TowerType;
import io.github.pkalogerop.towerDefense.world.Waves;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The gameplay screen ("view"). Passes input to the {@link GameWorld} ("model"), advances it every frame,
 * and draws the map, towers, enemies and projectiles. The UI (top bar, tower panel, game-over panel) is
 * Scene2D, drawn by BaseScreen's stage on top.
 *
 * <p>UI state lives here, not in the world, because it is about the interface rather than the rules:
 * <ul>
 *   <li><b>build mode</b> ({@link #buildType} != null): clicks on free tiles build that tower</li>
 *   <li><b>selection</b> ({@link #selectedTower} != null): the tower panel is open; U upgrades, S sells</li>
 * </ul>
 * The two are mutually exclusive. Right click (or Esc) clears both.
 *
 * <p>Input path: click → Stage (buttons/panels) → if not handled → {@link #screenInput()} (map + keys).
 */
public class GameScreen extends BaseScreen {

    private static final int STARTING_LIVES = 20;
    private static final int STARTING_GOLD = 150;
    private static final float HP_BAR_WIDTH = 32f;
    private static final float HP_BAR_HEIGHT = 4f;
    private static final Color SELECTION_COLOR = new Color(0.4f, 0.8f, 1f, 1f);

    /**
     * Kenney's turret heads point UP (90 degrees) while libGDX's angle 0 points RIGHT, so we subtract 90.
     * Their round body sits below the image centre (the barrel takes the top), so they must rotate around
     * the body centre, measured at 22 px from the bottom of the 64 px image. Otherwise they would wobble.
     */
    private static final float HEAD_ANGLE_OFFSET = -90f;
    private static final float HEAD_PIVOT_Y = 22f;

    private final Level level;
    private final GameWorld world;
    /** Draws the Tiled map. Shares our SpriteBatch, so it does not own (or dispose) it. */
    private final OrthogonalTiledMapRenderer mapRenderer;

    /** Sprite images by asset path. This screen created the textures, so it must dispose them. */
    private final Map<String, Texture> textures = new HashMap<>();
    private final Map<String, TextureRegion> regions = new HashMap<>();

    // UI (Scene2D actors, added to the stage).
    private final Hud hud;
    private final TowerPanel towerPanel;
    private final GameOverPanel gameOverPanel;
    private final Label messageLabel;

    /** Tower type placed by clicks, or null when not in build mode. */
    private TowerType buildType;
    /** Tower shown in the tower panel, or null. */
    private Tower selectedTower;

    // Tile under the mouse, or -1 when the mouse is outside the map or over a UI panel.
    private int hoverCol = -1;
    private int hoverRow = -1;

    /** Reused every frame, so we don't create new objects 60 times per second. */
    private final Vector2 mouse = new Vector2();
    private final Vector2 previewPos = new Vector2();

    // Debug overlays, toggled with G and P (off by default now that there is a real UI).
    private boolean showGrid = false;
    private boolean showPath = false;

    public GameScreen(TowerDefenseGame game) {
        super(game);
        level = Level.load("maps/level1.tmx");
        world = new GameWorld(level.getPath(), level, Waves.level1(), STARTING_LIVES, STARTING_GOLD);
        // Unit scale 1: one map pixel = one world unit, so a 64px tile spans 64 world units like our grid.
        mapRenderer = new OrthogonalTiledMapRenderer(level.getMap(), 1f, game.batch);

        List<String> files = new ArrayList<>();
        for (EnemyType type : EnemyType.ALL) files.addAll(type.sprites());
        for (TowerType type : TowerType.ALL) files.addAll(type.sprites());
        for (String file : files) {
            if (!textures.containsKey(file)) {
                Texture texture = new Texture(file);
                textures.put(file, texture);
                regions.put(file, new TextureRegion(texture));
            }
        }

        // UI. Method references (this::upgradeSelected) are passed as the buttons' callbacks.
        hud = new Hud(game.skin, TowerType.ALL, this::toggleBuildMode, world::startNextWave, this::goToMenu);
        towerPanel = new TowerPanel(game.skin, this::upgradeSelected, this::sellSelected);
        gameOverPanel = new GameOverPanel(game.skin, this::playAgain, this::goToMenu);
        messageLabel = new Label("", game.skin);
        messageLabel.setColor(UiSkin.WARNING);
        messageLabel.setAlignment(Align.center);
        messageLabel.setBounds(0, MAP_ROWS * TILE_SIZE - 44, TowerDefenseGame.WORLD_WIDTH, 30);
        messageLabel.setTouchable(Touchable.disabled); // purely visual: clicks go through it

        // Actors added later are drawn on top.
        stage.addActor(towerPanel);
        stage.addActor(hud);
        stage.addActor(messageLabel);
        stage.addActor(gameOverPanel);
    }

    // ------------------------------------------------------------------------------------------ input

    /** Map clicks and keyboard shortcuts: everything the UI didn't handle first. */
    @Override
    protected InputProcessor screenInput() {
        return new InputAdapter() {
            @Override
            public boolean touchDown(int screenX, int screenY, int pointer, int button) {
                if (isGameOver()) return true;
                updateHover();
                if (button == Input.Buttons.RIGHT) {
                    clearModes();
                } else if (button == Input.Buttons.LEFT) {
                    handleLeftClick();
                }
                return true;
            }

            @Override
            public boolean keyDown(int keycode) {
                return handleKey(keycode);
            }
        };
    }

    private boolean handleKey(int keycode) {
        if (isGameOver()) {
            if (keycode == Input.Keys.ENTER) playAgain();
            else if (keycode == Input.Keys.ESCAPE) goToMenu();
            return true;
        }
        switch (keycode) {
            case Input.Keys.ESCAPE -> {
                // First Esc cancels build mode / selection; Esc with nothing to cancel opens the menu.
                if (buildType != null || selectedTower != null) clearModes();
                else goToMenu();
            }
            case Input.Keys.SPACE -> world.startNextWave(); // ignored mid-wave
            case Input.Keys.NUM_1, Input.Keys.NUM_2 -> {
                int index = keycode - Input.Keys.NUM_1;
                if (index < TowerType.ALL.size()) toggleBuildMode(TowerType.ALL.get(index));
            }
            case Input.Keys.U -> upgradeSelected();
            case Input.Keys.S -> sellSelected();
            case Input.Keys.G -> showGrid = !showGrid;
            case Input.Keys.P -> showPath = !showPath;
            default -> {
                return false; // not ours
            }
        }
        return true;
    }

    /** Shop button / number key: enter build mode for this type, or leave it if already active. */
    private void toggleBuildMode(TowerType type) {
        if (buildType == type) {
            buildType = null;
        } else if (!world.canAfford(type.buildCost())) {
            showMessage("Not enough gold");
        } else {
            buildType = type;
            selectedTower = null;
        }
    }

    private void clearModes() {
        buildType = null;
        selectedTower = null;
    }

    private void handleLeftClick() {
        if (hoverCol == -1) return; // outside the map

        Tower clicked = world.towerAt(hoverCol, hoverRow);
        if (clicked != null) {
            // Clicking a tower always selects it, even in build mode.
            selectedTower = clicked;
            buildType = null;
        } else if (buildType != null) {
            // The world enforces the rules; we only check first to pick a helpful message.
            if (!world.canBuild(hoverCol, hoverRow)) {
                showMessage("Can't build here");
            } else if (!world.canAfford(buildType.buildCost())) {
                showMessage("Not enough gold");
            } else {
                world.buildTower(buildType, hoverCol, hoverRow); // stay in build mode to place more
            }
        } else {
            selectedTower = null; // click on empty ground = deselect
        }
    }

    private void upgradeSelected() {
        if (selectedTower == null) return;
        if (selectedTower.isMaxLevel()) {
            showMessage("Max level");
        } else if (!world.canAfford(selectedTower.upgradeCost())) {
            showMessage("Not enough gold");
        } else {
            world.upgradeTower(selectedTower);
        }
    }

    private void sellSelected() {
        if (selectedTower == null) return;
        if (world.sellTower(selectedTower)) selectedTower = null; // it no longer exists
    }

    private void playAgain() {
        game.changeScreen(new GameScreen(game));
    }

    private void goToMenu() {
        game.changeScreen(new MainMenuScreen(game));
    }

    /**
     * Shows a short warning that fades out. Scene2D "actions" animate actors over time: here wait 1 s,
     * then fade out over 0.5 s. They run in stage.act(), which BaseScreen calls every frame.
     */
    private void showMessage(String text) {
        messageLabel.setText(text);
        messageLabel.clearActions();
        messageLabel.getColor().a = 1f;
        messageLabel.addAction(Actions.sequence(Actions.delay(1f), Actions.fadeOut(0.5f)));
    }

    private boolean isGameOver() {
        return world.getState() == GameWorld.State.WON || world.getState() == GameWorld.State.LOST;
    }

    /** Tile under the mouse, ignoring positions outside the map or over a UI panel. */
    private void updateHover() {
        // Window pixels (y=0 at TOP) -> world units (y=0 at BOTTOM), accounting for scale and letterbox bars.
        viewport.unproject(mouse.set(Gdx.input.getX(), Gdx.input.getY()));

        boolean insideMap = mouse.x >= 0 && mouse.y >= 0
                && mouse.x < MAP_COLS * TILE_SIZE && mouse.y < MAP_ROWS * TILE_SIZE;
        // The stage shares our viewport, so world coordinates are also stage coordinates.
        boolean overUi = stage.hit(mouse.x, mouse.y, true) != null;
        if (insideMap && !overUi) {
            hoverCol = (int) (mouse.x / TILE_SIZE);
            hoverRow = (int) (mouse.y / TILE_SIZE);
        } else {
            hoverCol = hoverRow = -1;
        }
    }

    @Override
    protected void update(float delta) {
        updateHover();
        world.update(delta);

        // Refresh the UI from the (possibly changed) game state.
        hud.update(world, buildType);
        towerPanel.update(isGameOver() ? null : selectedTower, world);
        gameOverPanel.update(world);
    }

    // ---------------------------------------------------------------------------------------- drawing

    @Override
    protected void draw() {
        // Draw order = back to front: later things appear on top. The UI comes after all of this.
        mapRenderer.setView(camera);
        mapRenderer.render();

        drawGridAndHover();
        if (showPath) drawPath();
        drawSelection();
        drawSprites();
        drawBuildPreview();
        drawHpBars();
    }

    /** Grid lines and, in build mode, the red "can't build here" tile. Translucent, so blending must be on. */
    private void drawGridAndHover() {
        Gdx.gl.glEnable(GL20.GL_BLEND);

        if (buildType != null && hoverCol != -1 && !world.canBuild(hoverCol, hoverRow) && !isGameOver()) {
            game.shapes.begin(ShapeType.Filled);
            game.shapes.setColor(1f, 0.2f, 0.2f, 0.35f);
            game.shapes.rect(hoverCol * TILE_SIZE, hoverRow * TILE_SIZE, TILE_SIZE, TILE_SIZE);
            game.shapes.end();
        }

        if (showGrid) {
            game.shapes.begin(ShapeType.Line);
            game.shapes.setColor(0f, 0f, 0f, 0.2f);
            for (int col = 0; col < MAP_COLS; col++) {
                for (int row = 0; row < MAP_ROWS; row++) {
                    game.shapes.rect(col * TILE_SIZE, row * TILE_SIZE, TILE_SIZE, TILE_SIZE);
                }
            }
            game.shapes.end();
        }

        Gdx.gl.glDisable(GL20.GL_BLEND);
    }

    /** Enemy route: a thick yellow line through the waypoints, with a dot on each waypoint. */
    private void drawPath() {
        List<Vector2> path = level.getPath();
        game.shapes.begin(ShapeType.Filled);
        game.shapes.setColor(1f, 0.85f, 0.1f, 1f);
        for (int i = 0; i + 1 < path.size(); i++) {
            Vector2 a = path.get(i), b = path.get(i + 1);
            game.shapes.rectLine(a.x, a.y, b.x, b.y, 3f);
        }
        for (Vector2 p : path) game.shapes.circle(p.x, p.y, 6f);
        game.shapes.end();
    }

    /** The selected tower: its current range and a highlighted tile. */
    private void drawSelection() {
        if (selectedTower == null || isGameOver()) return;
        Vector2 pos = selectedTower.getPosition();
        drawRange(pos.x, pos.y, selectedTower.range(), SELECTION_COLOR);
        Gdx.gl.glEnable(GL20.GL_BLEND);
        game.shapes.begin(ShapeType.Filled);
        game.shapes.setColor(SELECTION_COLOR.r, SELECTION_COLOR.g, SELECTION_COLOR.b, 0.35f);
        game.shapes.rect(selectedTower.getCol() * TILE_SIZE, selectedTower.getRow() * TILE_SIZE, TILE_SIZE, TILE_SIZE);
        game.shapes.end();
        Gdx.gl.glDisable(GL20.GL_BLEND);
    }

    /** A translucent disc with a stronger outline. */
    private void drawRange(float cx, float cy, float range, Color color) {
        Gdx.gl.glEnable(GL20.GL_BLEND);
        game.shapes.begin(ShapeType.Filled);
        game.shapes.setColor(color.r, color.g, color.b, 0.12f);
        game.shapes.circle(cx, cy, range, 64);
        game.shapes.end();
        game.shapes.begin(ShapeType.Line);
        game.shapes.setColor(color.r, color.g, color.b, 0.6f);
        game.shapes.circle(cx, cy, range, 64);
        game.shapes.end();
        Gdx.gl.glDisable(GL20.GL_BLEND);
    }

    /** Towers, enemies and projectiles, all in ONE batch begin/end: fewer GPU round-trips. */
    private void drawSprites() {
        game.batch.begin();
        for (Tower tower : world.getTowers()) drawTower(tower.getType(), tower.getPosition(), tower.getAimDeg());
        for (Enemy enemy : world.getEnemies()) drawEnemy(enemy);
        for (Projectile projectile : world.getProjectiles()) {
            drawCentered(regions.get(projectile.getSource().projectileSprite()), projectile.getPosition(), 0f);
        }
        game.batch.end();
    }

    /** Base (fixed) + head (rotated around its body centre). Must be called between batch.begin()/end(). */
    private void drawTower(TowerType type, Vector2 pos, float aimDeg) {
        drawCentered(regions.get(type.baseSprite()), pos, 0f);
        TextureRegion head = regions.get(type.headSprite());
        float w = head.getRegionWidth(), h = head.getRegionHeight();
        game.batch.draw(head, pos.x - w / 2, pos.y - HEAD_PIVOT_Y, w / 2, HEAD_PIVOT_Y, w, h, 1f, 1f,
                aimDeg + HEAD_ANGLE_OFFSET);
    }

    /**
     * Each sprite layer is drawn centred on the enemy and rotated around its centre to face the direction
     * of travel. Kenney's units face right, which is 0 degrees in libGDX, so no extra offset is needed.
     */
    private void drawEnemy(Enemy enemy) {
        for (String file : enemy.getType().sprites()) {
            drawCentered(regions.get(file), enemy.getPosition(), enemy.getAngleDeg());
        }
    }

    private void drawCentered(TextureRegion region, Vector2 pos, float angleDeg) {
        float w = region.getRegionWidth(), h = region.getRegionHeight();
        game.batch.draw(region, pos.x - w / 2, pos.y - h / 2, w / 2, h / 2, w, h, 1f, 1f, angleDeg);
    }

    /**
     * In build mode, over a free tile: the tower's level-1 range plus a half-transparent "ghost".
     * Both turn red when the player can't afford it.
     */
    private void drawBuildPreview() {
        if (buildType == null || hoverCol == -1 || isGameOver() || !world.canBuild(hoverCol, hoverRow)) return;
        float cx = hoverCol * TILE_SIZE + TILE_SIZE / 2f, cy = hoverRow * TILE_SIZE + TILE_SIZE / 2f;
        boolean affordable = world.canAfford(buildType.buildCost());

        drawRange(cx, cy, buildType.levels().get(0).range(), affordable ? Color.WHITE : Color.RED);

        game.batch.begin();
        // setColor tints everything drawn next: here 60% opacity, and red if unaffordable.
        if (affordable) game.batch.setColor(1f, 1f, 1f, 0.6f); else game.batch.setColor(1f, 0.3f, 0.3f, 0.6f);
        drawTower(buildType, previewPos.set(cx, cy), 90f);
        game.batch.setColor(Color.WHITE); // the batch is shared: always reset
        game.batch.end();
    }

    /** Small red/green bar above damaged enemies only. */
    private void drawHpBars() {
        game.shapes.begin(ShapeType.Filled);
        for (Enemy enemy : world.getEnemies()) {
            float max = enemy.getType().maxHp();
            if (enemy.getHp() >= max) continue;
            float x = enemy.getPosition().x - HP_BAR_WIDTH / 2, y = enemy.getPosition().y + 26;
            game.shapes.setColor(0.8f, 0.1f, 0.1f, 1f);
            game.shapes.rect(x, y, HP_BAR_WIDTH, HP_BAR_HEIGHT);
            game.shapes.setColor(0.2f, 0.9f, 0.2f, 1f);
            game.shapes.rect(x, y, HP_BAR_WIDTH * Math.max(0f, enemy.getHp() / max), HP_BAR_HEIGHT);
        }
        game.shapes.end();
    }

    @Override
    public void dispose() {
        super.dispose();       // the stage
        mapRenderer.dispose(); // does NOT dispose game.batch: we passed it in, so the renderer doesn't own it
        level.dispose();       // frees the map and its tileset texture
        for (Texture texture : textures.values()) texture.dispose();
    }
}
