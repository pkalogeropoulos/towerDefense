package io.github.pkalogerop.towerDefense.screens;

import static io.github.pkalogerop.towerDefense.TowerDefenseGame.MAP_COLS;
import static io.github.pkalogerop.towerDefense.TowerDefenseGame.MAP_ROWS;
import static io.github.pkalogerop.towerDefense.TowerDefenseGame.TILE_SIZE;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer.ShapeType;
import com.badlogic.gdx.maps.tiled.renderers.OrthogonalTiledMapRenderer;
import com.badlogic.gdx.math.Vector2;
import io.github.pkalogerop.towerDefense.TowerDefenseGame;
import io.github.pkalogerop.towerDefense.world.Level;
import java.util.List;

/**
 * The gameplay screen: draws the level's map and (for now) debug overlays: the tile grid, the enemy path,
 * and a hover highlight that shows whether the tile under the mouse accepts a tower.
 */
public class GameScreen extends BaseScreen {

    private final Level level;
    /** Draws the Tiled map. Shares our SpriteBatch, so it does not own (or dispose) it. */
    private final OrthogonalTiledMapRenderer mapRenderer;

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
        // Unit scale 1: one map pixel = one world unit, so a 64px tile spans 64 world units like our grid.
        mapRenderer = new OrthogonalTiledMapRenderer(level.getMap(), 1f, game.batch);
    }

    @Override
    protected void update(float delta) {
        if (Gdx.input.isKeyJustPressed(Input.Keys.ESCAPE)) {
            game.changeScreen(new MainMenuScreen(game));
            return;
        }
        if (Gdx.input.isKeyJustPressed(Input.Keys.G)) showGrid = !showGrid;
        if (Gdx.input.isKeyJustPressed(Input.Keys.P)) showPath = !showPath;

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
        // 1. The map. setView tells the renderer what the camera sees, so it only draws visible tiles.
        mapRenderer.setView(camera);
        mapRenderer.render();

        // 2. Translucent overlays (blending must be on for alpha to work).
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

        if (showPath) drawPath();

        // 3. HUD strip (y 640..720): debug readout.
        game.batch.begin();
        String tile = hoverCol == -1 ? "-"
                : hoverCol + ", " + hoverRow + (level.isBuildable(hoverCol, hoverRow) ? "  (buildable)" : "  (blocked)");
        game.font.draw(game.batch, "Tile: " + tile, 16, 690);
        game.font.draw(game.batch, "G: grid   P: path   ESC: menu", 1000, 690);
        game.batch.end();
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

    @Override
    public void dispose() {
        mapRenderer.dispose(); // does NOT dispose game.batch: we passed it in, so the renderer doesn't own it
        level.dispose();       // frees the map and its tileset texture
    }
}
