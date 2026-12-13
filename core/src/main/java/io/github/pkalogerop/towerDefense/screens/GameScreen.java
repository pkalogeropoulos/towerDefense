package io.github.pkalogerop.towerDefense.screens;

import static io.github.pkalogerop.towerDefense.TowerDefenseGame.MAP_COLS;
import static io.github.pkalogerop.towerDefense.TowerDefenseGame.MAP_ROWS;
import static io.github.pkalogerop.towerDefense.TowerDefenseGame.TILE_SIZE;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer.ShapeType;
import com.badlogic.gdx.maps.tiled.renderers.OrthogonalTiledMapRenderer;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.Align;
import io.github.pkalogerop.towerDefense.TowerDefenseGame;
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
 * and draws what it contains: the map, towers, enemies, projectiles, HUD, plus debug overlays.
 *
 * <p>It also holds the UI state, which is about the interface rather than the game rules:
 * <ul>
 *   <li><b>build mode</b> ({@link #buildType} != null): clicks on free tiles build that tower</li>
 *   <li><b>selection</b> ({@link #selectedTower} != null): U upgrades it, S sells it</li>
 * </ul>
 * The two are mutually exclusive. Right click clears both.
 */
public class GameScreen extends BaseScreen {

    private static final int STARTING_LIVES = 20;
    private static final int STARTING_GOLD = 150;
    private static final float HP_BAR_WIDTH = 32f;
    private static final float HP_BAR_HEIGHT = 4f;
    private static final float MESSAGE_SECONDS = 1.5f;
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

    /** Tower type placed by clicks, or null when not in build mode. */
    private TowerType buildType;
    /** Tower that U/S act on, or null. */
    private Tower selectedTower;

    /** Short feedback such as "Not enough gold", shown for {@link #MESSAGE_SECONDS}. */
    private String message = "";
    private float messageTimer;

    // Tile under the mouse, or -1 when the mouse is outside the map.
    private int hoverCol = -1;
    private int hoverRow = -1;

    /** Reused every frame, so we don't create new objects 60 times per second. */
    private final Vector2 mouse = new Vector2();
    private final Vector2 previewPos = new Vector2();

    // Debug overlays, toggled with G and P.
    private boolean showGrid = true;
    private boolean showPath = true;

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
    }

    // ------------------------------------------------------------------------------------------ input

    @Override
    protected void update(float delta) {
        if (Gdx.input.isKeyJustPressed(Input.Keys.ESCAPE)) {
            game.changeScreen(new MainMenuScreen(game));
            return;
        }
        if (isGameOver() && Gdx.input.isKeyJustPressed(Input.Keys.ENTER)) {
            game.changeScreen(new MainMenuScreen(game));
            return;
        }
        if (Gdx.input.isKeyJustPressed(Input.Keys.SPACE)) world.startNextWave(); // ignored mid-wave
        if (Gdx.input.isKeyJustPressed(Input.Keys.NUM_1)) enterBuildMode(TowerType.GUN);
        if (Gdx.input.isKeyJustPressed(Input.Keys.NUM_2)) enterBuildMode(TowerType.CANNON);
        if (Gdx.input.isKeyJustPressed(Input.Keys.U)) upgradeSelected();
        if (Gdx.input.isKeyJustPressed(Input.Keys.S)) sellSelected();
        if (Gdx.input.isKeyJustPressed(Input.Keys.G)) showGrid = !showGrid;
        if (Gdx.input.isKeyJustPressed(Input.Keys.P)) showPath = !showPath;

        updateHover();
        if (Gdx.input.isButtonJustPressed(Input.Buttons.RIGHT)) {
            buildType = null;
            selectedTower = null;
        }
        if (Gdx.input.isButtonJustPressed(Input.Buttons.LEFT)) handleLeftClick();

        if (messageTimer > 0) messageTimer -= delta;
        world.update(delta);
    }

    private void enterBuildMode(TowerType type) {
        buildType = type;
        selectedTower = null;
    }

    private void handleLeftClick() {
        if (hoverCol == -1) return; // outside the map (HUD strip or letterbox bars)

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

    private void showMessage(String text) {
        message = text;
        messageTimer = MESSAGE_SECONDS;
    }

    private boolean isGameOver() {
        return world.getState() == GameWorld.State.WON || world.getState() == GameWorld.State.LOST;
    }

    private void updateHover() {
        // Window pixels (y=0 at TOP) -> world units (y=0 at BOTTOM), accounting for scale and letterbox bars.
        viewport.unproject(mouse.set(Gdx.input.getX(), Gdx.input.getY()));

        boolean insideMap = mouse.x >= 0 && mouse.y >= 0
                && mouse.x < MAP_COLS * TILE_SIZE && mouse.y < MAP_ROWS * TILE_SIZE;
        if (insideMap) {
            hoverCol = (int) (mouse.x / TILE_SIZE);
            hoverRow = (int) (mouse.y / TILE_SIZE);
        } else {
            hoverCol = hoverRow = -1;
        }
    }

    // ---------------------------------------------------------------------------------------- drawing

    @Override
    protected void draw() {
        // Draw order = back to front: later things appear on top.
        mapRenderer.setView(camera);
        mapRenderer.render();

        drawGridAndHover();
        if (showPath) drawPath();
        drawSelection();
        drawSprites();
        drawBuildPreview();
        drawHpBars();
        drawHud();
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
        if (selectedTower == null) return;
        Vector2 pos = selectedTower.getPosition();
        drawRange(pos.x, pos.y, selectedTower.range(), SELECTION_COLOR);
        Gdx.gl.glEnable(GL20.GL_BLEND);
        game.shapes.begin(ShapeType.Filled);
        game.shapes.setColor(0.4f, 0.8f, 1f, 0.35f);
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

    private void drawHud() {
        float w = TowerDefenseGame.WORLD_WIDTH;
        game.batch.begin();

        // Line 1: game status.
        String status = "Gold: " + world.getGold()
                + "     Lives: " + world.getLives()
                + "     Wave: " + world.getWaveNumber() + "/" + world.getWaveCount()
                + "     Enemies: " + world.getEnemies().size();
        game.font.draw(game.batch, status, 16, 700);
        game.font.draw(game.batch, "G: grid   P: path   ESC: menu", 1000, 700);

        // Line 2: depends on the UI mode.
        game.font.draw(game.batch, modeLine(), 16, 676);

        // Centre: wave hint, or the big end-of-game text.
        String hint = switch (world.getState()) {
            case BETWEEN_WAVES -> "Press SPACE to start wave " + (world.getWaveNumber() + 1);
            case WAVE_RUNNING -> "";
            case WON -> "VICTORY!   Press ENTER for the menu";
            case LOST -> "GAME OVER   Press ENTER for the menu";
        };
        if (isGameOver()) {
            game.font.getData().setScale(2.5f);
            game.font.draw(game.batch, hint, 0, 380, w, Align.center, false);
            game.font.getData().setScale(1f); // the font is shared: always reset
        } else if (messageTimer > 0) {
            // A feedback message temporarily takes the hint's place.
            game.font.setColor(1f, 0.45f, 0.4f, 1f);
            game.font.draw(game.batch, message, 0, 700, w, Align.center, false);
            game.font.setColor(Color.WHITE); // shared font: reset
        } else {
            game.font.draw(game.batch, hint, 0, 700, w, Align.center, false);
        }
        game.batch.end();
    }

    private String modeLine() {
        if (selectedTower != null) {
            Tower t = selectedTower;
            String stats = String.format("%s  L%d   dmg %.1f   %.1f shots/s   range %.2f tiles",
                    t.getType().name(), t.getLevel(), t.damage(), t.fireRate(), t.range() / TILE_SIZE);
            String upgrade = t.isMaxLevel() ? "MAX LEVEL" : "U: upgrade (" + t.upgradeCost() + "g)";
            return stats + "      " + upgrade + "   S: sell (+" + t.sellValue() + "g)   Right-click: deselect";
        }
        if (buildType != null) {
            return "Building: " + buildType.name() + " (" + buildType.buildCost() + "g)"
                    + "   click a free tile   Right-click: cancel";
        }
        return "1: Gun (" + TowerType.GUN.buildCost() + "g)   2: Cannon (" + TowerType.CANNON.buildCost() + "g)"
                + "   Click a tower to select it";
    }

    @Override
    public void dispose() {
        mapRenderer.dispose(); // does NOT dispose game.batch: we passed it in, so the renderer doesn't own it
        level.dispose();       // frees the map and its tileset texture
        for (Texture texture : textures.values()) texture.dispose();
    }
}
