package io.github.pkalogerop.towerDefense.world;

import java.util.List;

/** Short factories for test-only enemy and tower types, so each test states just the numbers it cares about. */
final class TestTypes {

    private TestTypes() {
    }

    /** An enemy type without sprites. */
    static EnemyType enemy(String id, int maxHp, float speed, int livesCost, int reward) {
        return new EnemyType(id, maxHp, speed, livesCost, reward, List.of());
    }

    /** Turn speed so high the turret faces any target within one frame: for tests that aren't about turning. */
    static final float INSTANT_TURN = 1_000_000f;

    /** A free, single-level tower type without sprites, whose turret turns instantly. */
    static TowerType tower(String id, float range, float fireRate, float damage, float projectileSpeed) {
        return tower(id, range, fireRate, damage, projectileSpeed, INSTANT_TURN);
    }

    /** A free, single-level tower type without sprites, with a given turn speed (degrees per second). */
    static TowerType tower(String id, float range, float fireRate, float damage, float projectileSpeed, float turnSpeed) {
        return new TowerType(id, id, projectileSpeed, turnSpeed,
                List.of(new TowerType.Level(0, range, fireRate, damage)), "", "", "", "");
    }
}
