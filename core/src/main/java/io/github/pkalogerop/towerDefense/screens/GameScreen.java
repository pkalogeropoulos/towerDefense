package io.github.pkalogerop.towerDefense.screens;

import static io.github.pkalogerop.towerDefense.TowerDefenseGame.MAP_COLS;
import static io.github.pkalogerop.towerDefense.TowerDefenseGame.MAP_ROWS;
import static io.github.pkalogerop.towerDefense.TowerDefenseGame.TILE_SIZE;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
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
import io.github.pkalogerop.towerDefense.world.Waves;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The gameplay screen ("view"). Passes input to the {@link GameWorld} ("model"), advances it every frame,
 * and draws what it contains: the map, enemies, HUD, plus debug overlays (grid, path, hover).
 */
public class GameScreen extends BaseScreen {

    private static final int STARTING_LIVES = 20;
    private static final float HP_BAR_WIDTH = 32f;
    private static final float HP_BAR_HEIGHT = 4f;

    private final Level level;
    private final GameWorld world;
    /** Draws the Tiled map. Shares our SpriteBatch, so it does not own (or dispose) it. */
    private final OrthogonalTiledMapRenderer mapRenderer;

    /** Sprite images by asset path. This screen created the textures, so it must dispose them. */
    private final Map<String, Texture> textures = new HashMap<>();
    private final Map<String, TextureRegion> regions = new HashMap<>();

    // Tile under the mouse, or -1 when the mouse is outside the map.
    private int hoverCol = -1;
    private int hoverRow = -1;

    /** Reused every frame, so we don't create a new object 60 times per second. */
    private final Vector2 mouse = new Vector2();

    // Debug overlays, toggled with G and P.
    private boolean showGrid = true;
    private boolean showPath = true;

    public GameScreen(TowerDefenseGame game) {
        super(game);
        level = Level.load("maps/level1.tmx");
        world = new GameWorld(level.getPath(), Waves.level1(), STARTING_LIVES);
        // Unit scale 1: one map pixel = one world unit, so a 64px tile spans 64 world units like our grid.
        mapRenderer = new OrthogonalTiledMapRenderer(level.getMap(), 1f, game.batch);

        for (EnemyType type : EnemyType.ALL) {
            for (String file : type.sprites()) {
                if (!textures.containsKey(file)) {
                    Texture texture = new Texture(file);
                    textures.put(file, texture);
                    regions.put(file, new TextureRegion(texture));
                }
            }
        }
    }

    @Override
    protected void update(float delta) {
        if (Gdx.input.isKeyJustPressed(Input.Keys.ESCAPE)) {
            game.changeScreen(new MainMenuScreen(game));
            return;
        }
        boolean gameOver = world.getState() == GameWorld.State.WON || world.getState() == GameWorld.State.LOST;
        if (gameOver && Gdx.input.isKeyJustPressed(Input.Keys.ENTER)) {
            game.changeScreen(new MainMenuScreen(game));
            return;
        }
        if (Gdx.input.isKeyJustPressed(Input.Keys.SPACE)) world.startNextWave(); // ignored mid-wave
        if (Gdx.input.isKeyJustPressed(Input.Keys.G)) showGrid = !showGrid;
        if (Gdx.input.isKeyJustPressed(Input.Keys.P)) showPath = !showPath;

        updateHover();
        world.update(delta);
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

    @Override
    protected void draw() {
        // Draw order = back to front: later things appear on top.
        // 1. The map. setView tells the renderer what the camera sees, so it only draws visible tiles.
        mapRenderer.setView(camera);
        mapRenderer.render();

        drawOverlays();
        if (showPath) drawPath();
        drawEnemies();
        drawHpBars();
        drawHud();
    }

    /** Hover highlight and grid. Translucent, so blending must be on for alpha to work. */
    private void drawOverlays() {
        Gdx.gl.glEnable(GL20.GL_BLEND);

        if (hoverCol != -1) {
            game.shapes.begin(ShapeType.Filled);
            if (level.isBuildable(hoverCol, hoverRow)) {
                game.shapes.setColor(0.2f, 1f, 0.2f, 0.35f); // green: a tower can go here
            } else {
                game.shapes.setColor(1f, 0.2f, 0.2f, 0.35f); // red: road / blocked
            }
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

    /**
     * Each sprite layer is drawn centred on the enemy and rotated around its centre to face the direction
     * of travel. Kenney's units face right, which is 0 degrees in libGDX, so no extra offset is needed.
     */
    private void drawEnemies() {
        game.batch.begin();
        for (Enemy enemy : world.getEnemies()) {
            Vector2 pos = enemy.getPosition();
            for (String file : enemy.getType().sprites()) {
                TextureRegion region = regions.get(file);
                float w = region.getRegionWidth(), h = region.getRegionHeight();
                game.batch.draw(region, pos.x - w / 2, pos.y - h / 2, w / 2, h / 2, w, h, 1f, 1f, enemy.getAngleDeg());
            }
        }
        game.batch.end();
    }

    /** Small red/green bar above damaged enemies only (none get damaged until towers arrive in step 4). */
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
        game.batch.begin();
        String status = "Lives: " + world.getLives()
                + "     Wave: " + world.getWaveNumber() + "/" + world.getWaveCount()
                + "     Enemies: " + world.getEnemies().size();
        game.font.draw(game.batch, status, 16, 700);

        String tile = hoverCol == -1 ? "-"
                : hoverCol + ", " + hoverRow + (level.isBuildable(hoverCol, hoverRow) ? "  (buildable)" : "  (blocked)");
        game.font.draw(game.batch, "Tile: " + tile, 16, 676);
        game.font.draw(game.batch, "G: grid   P: path   ESC: menu", 1000, 700);

        String hint = switch (world.getState()) {
            case BETWEEN_WAVES -> "Press SPACE to start wave " + (world.getWaveNumber() + 1);
            case WAVE_RUNNING -> "";
            case WON -> "VICTORY!   Press ENTER for the menu";
            case LOST -> "GAME OVER   Press ENTER for the menu";
        };
        float w = TowerDefenseGame.WORLD_WIDTH;
        if (world.getState() == GameWorld.State.WON || world.getState() == GameWorld.State.LOST) {
            game.font.getData().setScale(2.5f);
            game.font.draw(game.batch, hint, 0, 380, w, Align.center, false);
            game.font.getData().setScale(1f); // the font is shared: always reset
        } else {
            game.font.draw(game.batch, hint, 0, 700, w, Align.center, false);
        }
        game.batch.end();
    }

    @Override
    public void dispose() {
        mapRenderer.dispose(); // does NOT dispose game.batch: we passed it in, so the renderer doesn't own it
        level.dispose();       // frees the map and its tileset texture
        for (Texture texture : textures.values()) texture.dispose();
    }
}
