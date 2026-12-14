package io.github.pkalogerop.towerDefense.ui;

import static io.github.pkalogerop.towerDefense.TowerDefenseGame.TILE_SIZE;

import io.github.pkalogerop.towerDefense.world.TowerType;

/**
 * The stats text of a tower level, shared by the shop info box and the selected-tower panel so both always say
 * the same thing. Distances are shown in tiles, like in the JSON.
 */
public final class TowerText {

    private TowerText() {
    }

    /** "Damage 10.0   Rate 0.6/s   Range 3.00" plus a second line for special effects, if any. */
    public static String stats(TowerType type, int levelIndex) {
        TowerType.Level level = type.levels().get(levelIndex);
        StringBuilder text = new StringBuilder(String.format("Damage %.1f   Rate %.1f/s   Range %.2f",
                level.damage(), level.fireRate(), level.range() / TILE_SIZE));
        StringBuilder extra = new StringBuilder();
        if (level.splashRadius() > 0) extra.append(String.format("Splash %.2f   ", level.splashRadius() / TILE_SIZE));
        if (level.slowFactor() < 1f) {
            extra.append(String.format("Slow %d%% for %.0fs   ", Math.round((1 - level.slowFactor()) * 100), level.slowSeconds()));
        }
        if (level.knockback() > 0) extra.append(String.format("Push back %.1f tiles   ", level.knockback() / TILE_SIZE));
        if (level.chainCount() > 1) extra.append(String.format("Chain: %d enemies   ", level.chainCount()));
        if (level.snareSeconds() > 0) extra.append(String.format("Snare %.1fs   ", level.snareSeconds()));
        if (type.targetsAir()) extra.append(type.targetsGround() ? "Hits air" : "Air only");
        if (extra.length() > 0) text.append('\n').append(extra.toString().trim());
        return text.toString();
    }

    /** Shop info box: name and price, the description, then level-1 stats. */
    public static String shopInfo(TowerType type) {
        StringBuilder text = new StringBuilder(type.name()).append("   ").append(type.buildCost()).append('g');
        if (!type.description().isEmpty()) text.append('\n').append(type.description());
        return text.append("\n\n").append(stats(type, 0)).toString();
    }
}
