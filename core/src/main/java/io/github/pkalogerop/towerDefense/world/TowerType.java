package io.github.pkalogerop.towerDefense.world;

import static io.github.pkalogerop.towerDefense.TowerDefenseGame.TILE_SIZE;

import java.util.List;

/**
 * Everything shared by towers of one kind. Combat stats are per {@link Level}: level 1 is what you build,
 * each next level is an upgrade.
 *
 * @param id               unique name, e.g. "gun"
 * @param name             display name for the HUD
 * @param projectileSpeed  world units per second
 * @param turnSpeed        how fast the turret rotates, in degrees per second
 * @param levels           level 1 first; at least one
 * @param baseSprite       fixed bottom image
 * @param headSprite       turret image that rotates towards the target (Kenney heads point UP)
 * @param projectileSprite bullet image
 */
public record TowerType(String id, String name, float projectileSpeed, float turnSpeed, List<Level> levels,
                        String baseSprite, String headSprite, String projectileSprite) {

    /**
     * Stats of one tower level.
     *
     * @param cost     gold to build (level 1) or to upgrade to this level
     * @param range    world units from the tower centre (TILE_SIZE = one tile)
     * @param fireRate shots per second
     * @param damage   HP removed per hit
     */
    public record Level(int cost, float range, float fireRate, float damage) {
        public Level {
            if (cost < 0 || range <= 0 || fireRate <= 0 || damage < 0) throw new IllegalArgumentException("invalid level");
        }
    }

    // Hard-coded for now; step 6 moves these into a JSON data file.
    public static final TowerType GUN = new TowerType("gun", "Gun", 8f * TILE_SIZE, 540f,
            List.of(new Level(50, 2.5f * TILE_SIZE, 3f, 2f),
                    new Level(40, 2.75f * TILE_SIZE, 3.5f, 3f),
                    new Level(70, 3f * TILE_SIZE, 4f, 4.5f)),
            "sprites/tower_base_gun.png", "sprites/tower_head_gun.png", "sprites/bullet_gun.png");
    public static final TowerType CANNON = new TowerType("cannon", "Cannon", 6f * TILE_SIZE, 240f,
            List.of(new Level(120, 3.5f * TILE_SIZE, 0.7f, 12f),
                    new Level(90, 3.75f * TILE_SIZE, 0.8f, 18f),
                    new Level(150, 4f * TILE_SIZE, 0.9f, 28f)),
            "sprites/tower_base_cannon.png", "sprites/tower_head_cannon.png", "sprites/bullet_cannon.png");

    public static final List<TowerType> ALL = List.of(GUN, CANNON);

    public TowerType {
        if (projectileSpeed <= 0 || turnSpeed <= 0 || levels.isEmpty()) throw new IllegalArgumentException("invalid tower type " + id);
        levels = List.copyOf(levels);
    }

    /** Gold needed to build this tower (its level 1 cost). */
    public int buildCost() {
        return levels.get(0).cost();
    }

    /** Every image this tower type needs, for loading. */
    public List<String> sprites() {
        return List.of(baseSprite, headSprite, projectileSprite);
    }
}
