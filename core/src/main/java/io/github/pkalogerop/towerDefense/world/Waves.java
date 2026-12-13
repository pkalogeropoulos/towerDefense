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

    /**
     * Level 1. Without towers (until step 4) every enemy escapes: 6 + 7 + 6 = 19 lives, so you survive
     * all three waves with exactly 1 life left out of 20 and can see the VICTORY state.
     */
    public static List<Wave> level1() {
        return List.of(
                new Wave(List.of(
                        new SpawnGroup(SOLDIER, 6, 0.8f, 0f))),
                new Wave(List.of(
                        new SpawnGroup(SOLDIER, 4, 0.8f, 0f),
                        new SpawnGroup(SCOUT, 3, 0.5f, 1.5f))),
                new Wave(List.of(
                        new SpawnGroup(SOLDIER, 3, 0.8f, 0f),
                        new SpawnGroup(TANK, 1, 0f, 2f))));
    }
}
