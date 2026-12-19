package io.github.pkalogerop.towerDefense.world;

import com.badlogic.gdx.maps.MapLayer;
import com.badlogic.gdx.maps.MapObject;
import com.badlogic.gdx.maps.MapProperties;
import com.badlogic.gdx.maps.objects.PolylineMapObject;
import com.badlogic.gdx.maps.tiled.TiledMap;
import com.badlogic.gdx.maps.tiled.TiledMapTileLayer;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.maps.tiled.TmxMapLoader;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.Disposable;
import com.badlogic.gdx.utils.GdxRuntimeException;
import io.github.pkalogerop.towerDefense.TowerDefenseGame;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * A playable level, read from a Tiled map.
 *
 * <p>The rest of the game asks this class two questions: "where do enemies walk?" ({@link #getPaths()})
 * and "can I build here?" ({@link #isBuildable(int, int)}). Enemies and towers never touch Tiled
 * classes directly, so if we ever change how levels are stored, only this class changes.
 *
 * <p>Expected map layout (checked on load):
 * <ul>
 *   <li>20 x 10 tiles of 64 x 64 pixels</li>
 *   <li>a tile layer named {@code ground}; tiles whose tileset property {@code buildable} is true accept towers</li>
 *   <li>an object layer named {@code path} with one or more NAMED polylines: the enemy routes, in walking order</li>
 *   <li>optionally a tile layer named {@code decor} (trees, rocks): a tile with decoration blocks building. A
 *       decoration tile with a {@code sprite} property (the meadow tileset) is drawn by the game as that 3D
 *       sprite, standing up in the 3/4 view, instead of as a flat tile: see {@link #getDecor()}</li>
 * </ul>
 */
public class Level implements Disposable, BuildArea {

    public static final String GROUND_LAYER = "ground";
    public static final String PATH_LAYER = "path";
    public static final String DECOR_LAYER = "decor";
    public static final String BUILDABLE_PROPERTY = "buildable";
    public static final String SPRITE_PROPERTY = "sprite";

    /** A decoration drawn as a sprite on tile (col, row), row 0 at the bottom. */
    public record Decor(int col, int row, String sprite) {
    }

    private final String name;
    private final TiledMap map;
    private final Map<String, List<Vector2>> paths;
    /** Indexed [col][row], with row 0 at the BOTTOM (same as our world coordinates). */
    private final boolean[][] buildable;
    private final List<Decor> decor;

    /**
     * Loads a level from a .tmx file inside the assets folder, e.g. {@code "maps/level1.tmx"}. The tileset's
     * images are more detailed than the 64-unit grid they are drawn on (sharp on big screens), so its texture
     * gets mipmaps (pre-shrunk copies) to also look clean on small windows.
     */
    public static Level load(String file) {
        TmxMapLoader.Parameters p = new TmxMapLoader.Parameters();
        p.generateMipMaps = true;
        p.textureMinFilter = Texture.TextureFilter.MipMapLinearLinear;
        p.textureMagFilter = Texture.TextureFilter.Linear;
        return new Level(file, new TmxMapLoader().load(file, p));
    }

    /** Takes ownership of {@code map}: {@link #dispose()} will dispose it. */
    public Level(String name, TiledMap map) {
        this.name = name;
        this.map = map;
        try {
            checkSize();
            this.buildable = readBuildable();
            this.paths = readPaths();
            this.decor = readDecor();
        } catch (RuntimeException e) {
            map.dispose(); // don't leak the texture when the map is rejected
            throw e;
        }
    }

    private void checkSize() {
        MapProperties p = map.getProperties();
        int cols = p.get("width", Integer.class);
        int rows = p.get("height", Integer.class);
        int tileW = p.get("tilewidth", Integer.class);
        int tileH = p.get("tileheight", Integer.class);
        if (cols != TowerDefenseGame.MAP_COLS || rows != TowerDefenseGame.MAP_ROWS
                || tileW != TowerDefenseGame.TILE_SIZE || tileH != TowerDefenseGame.TILE_SIZE) {
            throw fail("map must be " + TowerDefenseGame.MAP_COLS + "x" + TowerDefenseGame.MAP_ROWS + " tiles of "
                    + TowerDefenseGame.TILE_SIZE + "px, but is " + cols + "x" + rows + " tiles of " + tileW + "x" + tileH + "px");
        }
    }

    private boolean[][] readBuildable() {
        MapLayer layer = map.getLayers().get(GROUND_LAYER);
        if (!(layer instanceof TiledMapTileLayer)) throw fail("missing tile layer '" + GROUND_LAYER + "'");
        TiledMapTileLayer ground = (TiledMapTileLayer) layer;
        MapLayer decorLayer = map.getLayers().get(DECOR_LAYER);
        if (decorLayer != null && !(decorLayer instanceof TiledMapTileLayer)) throw fail("'" + DECOR_LAYER + "' must be a tile layer");
        TiledMapTileLayer decor = (TiledMapTileLayer) decorLayer; // null when the map has no decor layer

        boolean[][] result = new boolean[TowerDefenseGame.MAP_COLS][TowerDefenseGame.MAP_ROWS];
        for (int col = 0; col < TowerDefenseGame.MAP_COLS; col++) {
            for (int row = 0; row < TowerDefenseGame.MAP_ROWS; row++) {
                // libGDX already flips Tiled's rows: getCell(col, 0) is the BOTTOM row, like our world.
                TiledMapTileLayer.Cell cell = ground.getCell(col, row);
                boolean groundAllows = cell != null && cell.getTile() != null
                        && cell.getTile().getProperties().get(BUILDABLE_PROPERTY, false, Boolean.class);
                boolean decorated = decor != null && decor.getCell(col, row) != null;
                result[col][row] = groundAllows && !decorated;
            }
        }
        return result;
    }

    /** Decoration tiles that name a sprite, bottom row first. */
    private List<Decor> readDecor() {
        if (!(map.getLayers().get(DECOR_LAYER) instanceof TiledMapTileLayer layer)) return List.of();
        List<Decor> result = new ArrayList<>();
        for (int row = 0; row < TowerDefenseGame.MAP_ROWS; row++) {
            for (int col = 0; col < TowerDefenseGame.MAP_COLS; col++) {
                TiledMapTileLayer.Cell cell = layer.getCell(col, row);
                if (cell == null || cell.getTile() == null) continue;
                String sprite = cell.getTile().getProperties().get(SPRITE_PROPERTY, String.class);
                if (sprite != null && !sprite.isBlank()) result.add(new Decor(col, row, sprite));
            }
        }
        return Collections.unmodifiableList(result);
    }

    /**
     * Every polyline in the path layer, by its object name, in map order. Each wave group picks one by name;
     * groups that name none use the first. A map with two entrances simply has two polylines.
     */
    private Map<String, List<Vector2>> readPaths() {
        MapLayer layer = map.getLayers().get(PATH_LAYER);
        if (layer == null) throw fail("missing object layer '" + PATH_LAYER + "'");

        Map<String, List<Vector2>> result = new LinkedHashMap<>();
        for (MapObject object : layer.getObjects()) {
            if (!(object instanceof PolylineMapObject polyline)) continue; // Java 16+ pattern matching
            String name = object.getName();
            if (name == null || name.isBlank()) throw fail("every polyline in '" + PATH_LAYER + "' needs a name");
            if (result.containsKey(name)) throw fail("two paths are named '" + name + "'");

            // Transformed vertices = points in world units, with the object's position applied and Y already
            // flipped by the loader (Tiled's Y grows downward, ours grows upward). Layout: x0, y0, x1, y1, ...
            float[] v = polyline.getPolyline().getTransformedVertices();
            if (v.length < 4) throw fail("path '" + name + "' needs at least 2 points");
            List<Vector2> points = new ArrayList<>(v.length / 2);
            for (int i = 0; i < v.length; i += 2) points.add(new Vector2(v[i], v[i + 1]));
            result.put(name, Collections.unmodifiableList(points));
        }
        if (result.isEmpty()) throw fail("layer '" + PATH_LAYER + "' has no polyline");
        return Collections.unmodifiableMap(result);
    }

    private GdxRuntimeException fail(String reason) {
        return new GdxRuntimeException(name + ": " + reason);
    }

    public TiledMap getMap() {
        return map;
    }

    /**
     * Enemy routes by name, in map order (the first is the default), as waypoints in world units. The first
     * and last points may lie outside the map so enemies walk in from (and out of) the screen edge.
     * Read-only.
     */
    public Map<String, List<Vector2>> getPaths() {
        return paths;
    }

    /** Decorations the game draws as sprites (they also block building, like every decoration). Read-only. */
    public List<Decor> getDecor() {
        return decor;
    }

    /** The first (default) route. */
    public List<Vector2> getPath() {
        return paths.values().iterator().next();
    }

    /** True if a tower may be built on this tile. Tiles outside the map are never buildable. */
    @Override
    public boolean isBuildable(int col, int row) {
        return col >= 0 && row >= 0 && col < TowerDefenseGame.MAP_COLS && row < TowerDefenseGame.MAP_ROWS
                && buildable[col][row];
    }

    @Override
    public void dispose() {
        map.dispose(); // frees the tileset texture(s) the loader created
    }
}
