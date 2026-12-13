package io.github.pkalogerop.towerDefense.world;

import static io.github.pkalogerop.towerDefense.world.EnemyType.SCOUT;
import static io.github.pkalogerop.towerDefense.world.EnemyType.SOLDIER;
import static io.github.pkalogerop.towerDefense.world.EnemyType.TANK;

import io.github.pkalogerop.towerDefense.world.Wave.SpawnGroup;
import java.util.List;

/** Wave definitions. Hard-coded for now; step 6 moves them into a JSON data file per level. */
public final class Waves {

    private Waves() {
    }

    /** Level 1. With 20 lives and no towers you lose during wave 2 (6 + 14 escapes). */
    public static List<Wave> level1() {
        return List.of(
                new Wave(List.of(
                        new SpawnGroup(SOLDIER, 6, 0.8f, 0f))),
                new Wave(List.of(
                        new SpawnGroup(SOLDIER, 10, 0.7f, 0f),
                        new SpawnGroup(SCOUT, 4, 0.5f, 1.5f))),
                new Wave(List.of(
                        new SpawnGroup(SOLDIER, 8, 0.7f, 0f),
                        new SpawnGroup(TANK, 3, 2.5f, 2f))));
    }
}
