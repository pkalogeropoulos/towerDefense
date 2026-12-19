package io.github.pkalogerop.towerDefense.screens;

import static io.github.pkalogerop.towerDefense.TowerDefenseGame.MAP_COLS;
import static io.github.pkalogerop.towerDefense.TowerDefenseGame.MAP_ROWS;
import static io.github.pkalogerop.towerDefense.TowerDefenseGame.TILE_SIZE;
import static io.github.pkalogerop.towerDefense.TowerDefenseGame.WORLD_HEIGHT;
import static io.github.pkalogerop.towerDefense.TowerDefenseGame.WORLD_WIDTH;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.Disposable;
import io.github.pkalogerop.towerDefense.TowerDefenseGame;
import io.github.pkalogerop.towerDefense.art.DepthOrder;
import io.github.pkalogerop.towerDefense.art.MapDrawing;
import io.github.pkalogerop.towerDefense.art.Palette;
import io.github.pkalogerop.towerDefense.art.Sprite;
import io.github.pkalogerop.towerDefense.effects.CloudShadows;
import io.github.pkalogerop.towerDefense.world.Level;
import io.github.pkalogerop.towerDefense.world.Path;
import io.github.pkalogerop.towerDefense.world.TowerType;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * A living meadow behind the menus: a real map with towers that turn to follow aliens marching along the roads,
 * UFOs crossing the sky with their shadows, and drifting clouds, all dimmed so the menu stays readable.
 * Pure decoration: no game rules run here.
 */
final class MenuBackdrop implements Disposable {

    /** The map shown (a busy one: three roads). */
    private static final String MAP = "maps/level16.tmx";
    private static final int TOWERS = 8;
    /** Enemies walking each road, the gap between them (units), and their walking speed range (units/s). */
    private static final int WALKERS_PER_ROAD = 4;
    private static final float WALKER_GAP = 170f, WALK_SPEED_MIN = 40f, WALK_SPEED_MAX = 75f;
    private static final String[] WALKER_SPRITES = {"soldier", "scout", "armored", "tank", "moto", "heavy_tank"};
    private static final float FLY_HEIGHT = 34f;
    /** How far a tower looks for an alien to aim at, and how fast heads turn otherwise (degrees per second). */
    private static final float AIM_RANGE = 220f, IDLE_TURN = 12f;
    /** The dimming veil over everything (menus need contrast), navy at this opacity. */
    private final float veil;

    private record Placed(TowerType type, int level, float x, float y, float idleOffset) {
    }

    private static final class Walker {
        final Sprite sprite;
        final Path path;
        final float speed;
        float distance;

        Walker(Sprite sprite, Path path, float distance, float speed) {
            this.sprite = sprite;
            this.path = path;
            this.distance = distance;
            this.speed = speed;
        }
    }

    private static final class Flyer {
        final Sprite sprite, shadow;
        float x, y;
        final float vx, vy;

        Flyer(Sprite sprite, Sprite shadow, float x, float y, float vx, float vy) {
            this.sprite = sprite;
            this.shadow = shadow;
            this.x = x;
            this.y = y;
            this.vx = vx;
            this.vy = vy;
        }
    }

    private final TowerDefenseGame game;
    private final Level level;
    private final List<Placed> towers = new ArrayList<>();
    private final List<Walker> walkers = new ArrayList<>();
    private final List<Flyer> flyers = new ArrayList<>();
    private final CloudShadows clouds = new CloudShadows(42, 3, MAP_COLS * TILE_SIZE, MAP_ROWS * TILE_SIZE);
    private final List<Object> sorted = new ArrayList<>();
    private final Vector2 tmp = new Vector2();
    /** Zooms the 1280 x 640 map to fill the 720-high screen (uniformly, trimming a little at the sides). */
    private final com.badlogic.gdx.math.Matrix4 zoom = new com.badlogic.gdx.math.Matrix4();
    private float time;

    /** @param veil opacity of the navy veil over the scene (0 = none) */
    MenuBackdrop(TowerDefenseGame game, float veil) {
        this.game = game;
        this.veil = veil;
        this.level = Level.load(MAP);
        placeTowers();
        int i = 0;
        for (Map.Entry<String, List<Vector2>> e : level.getPaths().entrySet()) {
            if (e.getKey().startsWith("air")) continue; // flight lanes: the UFOs fly freely instead
            Path path = new Path(e.getValue());
            for (int w = 0; w < WALKERS_PER_ROAD; w++, i++) {
                Sprite sprite = game.sprites.get(WALKER_SPRITES[i % WALKER_SPRITES.length]);
                walkers.add(new Walker(sprite, path, w * WALKER_GAP + i * 37f,
                        WALK_SPEED_MIN + (i * 13 % 10) / 10f * (WALK_SPEED_MAX - WALK_SPEED_MIN)));
            }
        }
        String[] ufos = {"bomber", "jet", "sky_fortress"};
        for (int f = 0; f < ufos.length; f++) {
            flyers.add(new Flyer(game.sprites.get(ufos[f]), game.sprites.shadowOf(ufos[f]),
                    f * 430f, 150f + f * 170f, 55f + f * 25f, f == 1 ? -14f : 9f));
        }
    }

    /** Towers on buildable tiles next to a road, spread over the map, one of each type, mixed levels. */
    private void placeTowers() {
        List<int[]> spots = new ArrayList<>();
        for (int col = 1; col < MAP_COLS - 1; col++) {
            for (int row = 1; row < MAP_ROWS - 1; row++) {
                boolean centre = col >= 6 && col <= 13 && row >= 2 && row <= 7; // behind the menu: keep it calm
                if (!centre && level.isBuildable(col, row) && nextToRoad(col, row)) spots.add(new int[] {col, row});
            }
        }
        List<TowerType> types = game.content.towers();
        int step = Math.max(1, spots.size() / TOWERS);
        for (int i = 0; i < TOWERS && i * step < spots.size(); i++) {
            int[] s = spots.get(i * step);
            TowerType type = types.get(i % types.size());
            towers.add(new Placed(type, i % type.levels().size() + 1, s[0] * TILE_SIZE + TILE_SIZE / 2f,
                    s[1] * TILE_SIZE + TILE_SIZE / 2f, i * 70f));
        }
    }

    /** A road tile is one you can't build on that holds no decoration. */
    private boolean nextToRoad(int col, int row) {
        int[][] around = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        for (int[] d : around) {
            int c = col + d[0], r = row + d[1];
            if (!level.isBuildable(c, r) && !decorAt(c, r)) return true;
        }
        return false;
    }

    private boolean decorAt(int col, int row) {
        for (Level.Decor d : level.getDecor()) if (d.col() == col && d.row() == row) return true;
        return false;
    }

    void update(float delta) {
        time += delta;
        for (Walker w : walkers) w.distance = (w.distance + w.speed * delta) % w.path.length();
        float w = MAP_COLS * TILE_SIZE, h = MAP_ROWS * TILE_SIZE, margin = 80f;
        for (Flyer f : flyers) {
            f.x += f.vx * delta;
            f.y += f.vy * delta;
            if (f.x > w + margin) f.x = -margin;
            if (f.y > h + margin) f.y = -margin;
            if (f.y < -margin) f.y = h + margin;
        }
        clouds.update(delta);
    }

    /** Draws the scene over the whole screen. The batch must not be drawing yet. */
    void draw(Batch batch, ShapeRenderer shapes) {
        // The map is 640 high but the screen 720: zoom in a little (same factor both ways, no stretching), centred.
        float s = WORLD_HEIGHT / (MAP_ROWS * TILE_SIZE);
        zoom.idt().translate(-(MAP_COLS * TILE_SIZE * s - WORLD_WIDTH) / 2f, 0, 0).scale(s, s, 1);
        batch.setTransformMatrix(zoom);
        batch.begin();
        MapDrawing.drawGround(batch, level);
        for (Flyer f : flyers) if (f.shadow != null) f.shadow.draw(batch, f.x + 8, f.y - 6, 0);

        sorted.clear();
        sorted.addAll(level.getDecor());
        sorted.addAll(towers);
        sorted.addAll(walkers);
        sorted.sort((a, b) -> DepthOrder.compare(groundY(a), along(a), groundY(b), along(b)));
        for (Object o : sorted) {
            if (o instanceof Level.Decor d) MapDrawing.drawDecor(batch, game.sprites, d);
            else if (o instanceof Placed t) drawTower(batch, t);
            else {
                Walker w = (Walker) o;
                w.path.pointAt(w.distance, tmp);
                w.sprite.draw(batch, tmp.x, tmp.y, w.path.angleAt(w.distance));
            }
        }
        for (Flyer f : flyers) f.sprite.draw(batch, f.x, f.y + FLY_HEIGHT, MathUtils.atan2(f.vy, f.vx) * MathUtils.radiansToDegrees);
        clouds.draw(batch, game.atlas.findRegion("fx_cloud"), 0.11f);
        batch.end();
        batch.setTransformMatrix(zoom.idt());

        if (veil > 0) {
            Gdx.gl.glEnable(GL20.GL_BLEND);
            Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
            shapes.begin(ShapeRenderer.ShapeType.Filled);
            shapes.setColor(Palette.NAVY.r, Palette.NAVY.g, Palette.NAVY.b, veil);
            shapes.rect(0, 0, WORLD_WIDTH, WORLD_HEIGHT);
            shapes.end();
            Gdx.gl.glDisable(GL20.GL_BLEND);
        }
    }

    /** Body and head; the head follows the nearest alien in range, or slowly looks around. */
    private void drawTower(Batch batch, Placed t) {
        Sprite body = game.sprites.towerBody(t.type().baseSprite(), t.level());
        body.draw(batch, t.x(), t.y(), 0f);
        float aim = time * IDLE_TURN + t.idleOffset(), best = AIM_RANGE;
        for (Walker w : walkers) {
            w.path.pointAt(w.distance, tmp);
            float d = tmp.dst(t.x(), t.y());
            if (d < best) {
                best = d;
                aim = MathUtils.atan2(tmp.y - t.y(), tmp.x - t.x()) * MathUtils.radiansToDegrees;
            }
        }
        game.sprites.get(t.type().headSprite()).draw(batch, t.x(), t.y() + body.top(), aim);
    }

    /** Tie-breaker at equal heights: how far along its road a walker is (see DepthOrder). */
    private static float along(Object o) {
        return o instanceof Walker w ? w.distance : 0f;
    }

    private float groundY(Object o) {
        if (o instanceof Level.Decor d) return MapDrawing.depthY(d);
        if (o instanceof Placed t) return t.y();
        Walker w = (Walker) o;
        return w.path.pointAt(w.distance, tmp).y;
    }

    @Override
    public void dispose() {
        level.dispose();
    }
}
