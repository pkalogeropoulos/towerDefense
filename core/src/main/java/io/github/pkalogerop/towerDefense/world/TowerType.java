package io.github.pkalogerop.towerDefense.world;

import static io.github.pkalogerop.towerDefense.TowerDefenseGame.TILE_SIZE;

import java.util.List;

/**
 * Stats shared by every tower of one kind.
 *
 * @param id              unique name, e.g. "gun"
 * @param name            display name for the HUD
 * @param range           world units from the tower centre (TILE_SIZE = one tile)
 * @param fireRate        shots per second
 * @param damage          HP removed per hit
 * @param projectileSpeed world units per second
 * @param baseSprite      fixed bottom image
 * @param headSprite      turret image that rotates towards the target (Kenney heads point UP)
 * @param projectileSprite bullet image
 */
public record TowerType(String id, String name, float range, float fireRate, float damage, float projectileSpeed,
                        String baseSprite, String headSprite, String projectileSprite) {

    // Hard-coded for now; step 6 moves these into a JSON data file.
    public static final TowerType GUN = new TowerType("gun", "Gun",
            2.5f * TILE_SIZE, 3f, 2f, 8f * TILE_SIZE,
            "sprites/tower_base_gun.png", "sprites/tower_head_gun.png", "sprites/bullet_gun.png");
    public static final TowerType CANNON = new TowerType("cannon", "Cannon",
            3.5f * TILE_SIZE, 0.7f, 12f, 6f * TILE_SIZE,
            "sprites/tower_base_cannon.png", "sprites/tower_head_cannon.png", "sprites/bullet_cannon.png");

    public static final List<TowerType> ALL = List.of(GUN, CANNON);

    public TowerType {
        if (range <= 0 || fireRate <= 0 || damage < 0 || projectileSpeed <= 0) {
            throw new IllegalArgumentException("invalid stats for " + id);
        }
    }

    /** Every image this tower type needs, for loading. */
    public List<String> sprites() {
        return List.of(baseSprite, headSprite, projectileSprite);
    }
}
