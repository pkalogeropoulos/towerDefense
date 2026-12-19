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
 * @param baseSprite       the tower body (rendered once per level: {@code <base>_1}, {@code <base>_2}, ...)
 * @param headSprite       the turret that turns towards the target (32 pre-rendered angles)
 * @param projectileSprite the shot
 * @param fireSound        sound file played on every shot
 * @param targetsGround    can shoot walking enemies
 * @param targetsAir       can shoot flying enemies
 * @param description      one line for the shop info box ("Lightning that jumps between enemies"); may be empty
 */
public record TowerType(String id, String name, float projectileSpeed, float turnSpeed, List<Level> levels,
                        String baseSprite, String headSprite, String projectileSprite, String fireSound,
                        boolean targetsGround, boolean targetsAir, String description) {

    /**
     * Stats of one tower level.
     *
     * @param cost     gold to build (level 1) or to upgrade to this level
     * @param range    world units from the tower centre (the JSON uses tiles)
     * @param fireRate shots per second
     * @param damage   HP removed per hit
     * @param splashRadius world units around the impact in which every enemy is hit; 0 = single target
     * @param slowFactor   speed multiplier applied on hit (0.6 = 40% slower); 1 = no slow
     * @param slowSeconds  how long the slow lasts
     * @param knockback    world units the enemy is pushed back along its path on hit; 0 = none
     * @param chainCount   enemies hit in total by a chain-lightning shot, the target included; 1 = no chain
     * @param chainJump    max world units between two consecutive enemies of a chain
     * @param snareSeconds how long a hit pins the enemy in place; 0 = no snare
     */
    public record Level(int cost, float range, float fireRate, float damage,
                        float splashRadius, float slowFactor, float slowSeconds, float knockback,
                        int chainCount, float chainJump, float snareSeconds) {
        public Level {
            if (cost < 0 || range <= 0 || fireRate <= 0 || damage < 0 || splashRadius < 0
                    || slowFactor <= 0 || slowFactor > 1 || slowSeconds < 0 || knockback < 0
                    || chainCount < 1 || chainJump < 0 || (chainCount > 1 && chainJump <= 0) || snareSeconds < 0) {
                throw new IllegalArgumentException("invalid level");
            }
        }

        /** A level without chain or snare. */
        public Level(int cost, float range, float fireRate, float damage,
                     float splashRadius, float slowFactor, float slowSeconds, float knockback) {
            this(cost, range, fireRate, damage, splashRadius, slowFactor, slowSeconds, knockback, 1, 0f, 0f);
        }

        /** A plain level: single target, no slow, no knockback. */
        public Level(int cost, float range, float fireRate, float damage) {
            this(cost, range, fireRate, damage, 0f, 1f, 0f, 0f);
        }
    }

    public TowerType {
        if (projectileSpeed <= 0 || turnSpeed <= 0 || levels.isEmpty() || (!targetsGround && !targetsAir)) {
            throw new IllegalArgumentException("invalid tower type " + id);
        }
        levels = List.copyOf(levels);
    }

    /** A tower that only targets ground enemies, without a description. */
    public TowerType(String id, String name, float projectileSpeed, float turnSpeed, List<Level> levels,
                     String baseSprite, String headSprite, String projectileSprite, String fireSound) {
        this(id, name, projectileSpeed, turnSpeed, levels, baseSprite, headSprite, projectileSprite, fireSound, true, false);
    }

    /** A tower with the given targets, without a description. */
    public TowerType(String id, String name, float projectileSpeed, float turnSpeed, List<Level> levels,
                     String baseSprite, String headSprite, String projectileSprite, String fireSound,
                     boolean targetsGround, boolean targetsAir) {
        this(id, name, projectileSpeed, turnSpeed, levels, baseSprite, headSprite, projectileSprite, fireSound,
                targetsGround, targetsAir, "");
    }

    /** True if this tower may shoot at {@code enemy} (ground or air). */
    public boolean canTarget(Enemy enemy) {
        return enemy.isFlying() ? targetsAir : targetsGround;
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
