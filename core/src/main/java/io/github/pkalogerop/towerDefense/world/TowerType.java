package io.github.pkalogerop.towerDefense.world;

import java.util.List;

/**
 * Everything shared by towers of one kind, loaded from {@code data/towers.json}. Combat stats are per {@link Level}: level 1 is what you build,
 * each next level is an upgrade.
 *
 * @param id               unique name, e.g. "gun"
 * @param name             display name for the HUD
 * @param projectileSpeed  world units per second (the JSON uses tiles per second)
 * @param turnSpeed        how fast the turret rotates, in degrees per second
 * @param levels           level 1 first; at least one
 * @param baseSprite       fixed bottom image
 * @param headSprite       turret image that rotates towards the target (Kenney heads point UP)
 * @param projectileSprite bullet image
 * @param fireSound        sound file played on every shot
 */
public record TowerType(String id, String name, float projectileSpeed, float turnSpeed, List<Level> levels,
                        String baseSprite, String headSprite, String projectileSprite, String fireSound) {

    /**
     * Stats of one tower level.
     *
     * @param cost     gold to build (level 1) or to upgrade to this level
     * @param range    world units from the tower centre (the JSON uses tiles)
     * @param fireRate shots per second
     * @param damage   HP removed per hit
     */
    public record Level(int cost, float range, float fireRate, float damage) {
        public Level {
            if (cost < 0 || range <= 0 || fireRate <= 0 || damage < 0) throw new IllegalArgumentException("invalid level");
        }
    }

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
