package io.github.pkalogerop.towerDefense.world;

import java.util.List;

/**
 * One wave: groups of enemies released one after another.
 * Example: {@code new Wave(List.of(new SpawnGroup(SOLDIER, 5, 0.8f, 0f), new SpawnGroup(TANK, 2, 2f, 3f)))}
 * = 5 soldiers, one every 0.8 s, then after a 3 s pause 2 tanks, one every 2 s.
 */
public record Wave(List<SpawnGroup> groups) {

    public Wave {
        if (groups.isEmpty()) throw new IllegalArgumentException("a wave needs at least one group");
        groups = List.copyOf(groups);
    }

    /**
     * @param type        what to spawn
     * @param count       how many
     * @param interval    seconds between two enemies of this group
     * @param delayBefore seconds to wait before this group's first enemy
     * @param path        name of the map path to walk (or fly), or null for the map's first path
     */
    public record SpawnGroup(EnemyType type, int count, float interval, float delayBefore, String path) {
        public SpawnGroup {
            if (count <= 0 || interval < 0 || delayBefore < 0) throw new IllegalArgumentException("invalid spawn group");
        }

        /** A group on the map's first path. */
        public SpawnGroup(EnemyType type, int count, float interval, float delayBefore) {
            this(type, count, interval, delayBefore, null);
        }
    }
}
