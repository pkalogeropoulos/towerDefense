package io.github.pkalogerop.towerDefense.art;

import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.maps.MapLayers;
import com.badlogic.gdx.maps.tiled.TiledMapTileLayer;
import io.github.pkalogerop.towerDefense.TowerDefenseGame;
import io.github.pkalogerop.towerDefense.world.Level;

/**
 * Drawing a level's map the same way everywhere (the battle, the title screen backdrop): the ground tiles, and
 * the decorations as standing 3D sprites.
 */
public final class MapDrawing {

    private static final int T = TowerDefenseGame.TILE_SIZE;

    private MapDrawing() {
    }

    /**
     * The ground: every tile layer except the decorations (drawn as sprites when they name one), each tile into
     * its 64 x 64 cell. The tileset's images have more pixels than that (sharp on big screens), so they are
     * drawn at the grid size, not their pixel size (which libGDX's own map renderer would do).
     * Between batch.begin() and end().
     */
    public static void drawGround(Batch batch, Level level) {
        MapLayers layers = level.getMap().getLayers();
        for (int i = 0; i < layers.size(); i++) {
            if (!(layers.get(i) instanceof TiledMapTileLayer layer)) continue; // e.g. the path objects
            if (Level.DECOR_LAYER.equals(layer.getName()) && !level.getDecor().isEmpty()) continue;
            for (int row = 0; row < TowerDefenseGame.MAP_ROWS; row++) {
                for (int col = 0; col < TowerDefenseGame.MAP_COLS; col++) {
                    TiledMapTileLayer.Cell cell = layer.getCell(col, row);
                    if (cell == null || cell.getTile() == null) continue;
                    batch.draw(cell.getTile().getTextureRegion(), col * T, row * T, T, T);
                }
            }
        }
    }

    /**
     * A decoration, standing on its tile. Each tile turns its decoration by a different quarter turn (fixed per
     * tile), so a row of the same tree doesn't look copy-pasted. Between batch.begin() and end().
     */
    public static void drawDecor(Batch batch, Sprites sprites, Level.Decor d) {
        float angle = 90f * ((d.col() * 7 + d.row() * 3) % 4);
        sprites.get(d.sprite()).draw(batch, d.col() * T + T / 2f, d.row() * T + T / 2f, angle);
    }

    /** Map y of a decoration's ground point, for back-to-front sorting. */
    public static float depthY(Level.Decor d) {
        return d.row() * T + T / 2f;
    }
}
