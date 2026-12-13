package io.github.pkalogerop.towerDefense.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.pkalogerop.towerDefense.world.Wave.SpawnGroup;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class WaveSpawnerTest {

    private static final EnemyType A = new EnemyType("a", 1, 1f, 1, List.of());
    private static final EnemyType B = new EnemyType("b", 1, 1f, 1, List.of());

    private final List<EnemyType> spawned = new ArrayList<>();

    @Test
    void spawnsAtTheRightTimes() {
        // 3 x A, one per second, first one immediately.
        WaveSpawner spawner = new WaveSpawner(new Wave(List.of(new SpawnGroup(A, 3, 1f, 0f))));

        spawner.update(0.01f, spawned::add);
        assertEquals(1, spawned.size(), "first enemy comes immediately");
        spawner.update(0.98f, spawned::add);
        assertEquals(1, spawned.size(), "second not due yet (0.99 s)");
        spawner.update(0.02f, spawned::add);
        assertEquals(2, spawned.size(), "second at 1.0 s");
        assertFalse(spawner.isFinished());
        spawner.update(1f, spawned::add);
        assertEquals(3, spawned.size());
        assertTrue(spawner.isFinished());
    }

    @Test
    void longFrameSpawnsSeveralEnemies() {
        WaveSpawner spawner = new WaveSpawner(new Wave(List.of(new SpawnGroup(A, 5, 0.5f, 0f))));
        spawner.update(1.2f, spawned::add); // due at 0, 0.5, 1.0
        assertEquals(3, spawned.size());
    }

    @Test
    void waitsBetweenGroupsAndKeepsOrder() {
        WaveSpawner spawner = new WaveSpawner(new Wave(List.of(
                new SpawnGroup(A, 2, 1f, 0f),     // t = 0, 1
                new SpawnGroup(B, 1, 0f, 3f))));  // t = 1 + 3 = 4

        spawner.update(3.9f, spawned::add);
        assertEquals(List.of(A, A), spawned);
        spawner.update(0.2f, spawned::add);
        assertEquals(List.of(A, A, B), spawned);
        assertTrue(spawner.isFinished());

        spawner.update(10f, spawned::add);
        assertEquals(3, spawned.size(), "nothing more after the wave is finished");
    }
}
