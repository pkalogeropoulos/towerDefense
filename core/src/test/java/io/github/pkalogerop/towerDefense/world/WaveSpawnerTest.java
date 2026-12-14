package io.github.pkalogerop.towerDefense.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.pkalogerop.towerDefense.world.Wave.SpawnGroup;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class WaveSpawnerTest {

    private static final EnemyType A = TestTypes.enemy("a", 1, 1f, 1, 0);
    private static final EnemyType B = TestTypes.enemy("b", 1, 1f, 1, 0);

    private final List<EnemyType> spawned = new ArrayList<>();

    @Test
    void spawnsAtTheRightTimes() {
        // 3 x A, one per second, first one immediately.
        WaveSpawner spawner = new WaveSpawner(new Wave(List.of(new SpawnGroup(A, 3, 1f, 0f))));

        spawner.update(0.01f, g -> spawned.add(g.type()));
        assertEquals(1, spawned.size(), "first enemy comes immediately");
        spawner.update(0.98f, g -> spawned.add(g.type()));
        assertEquals(1, spawned.size(), "second not due yet (0.99 s)");
        spawner.update(0.02f, g -> spawned.add(g.type()));
        assertEquals(2, spawned.size(), "second at 1.0 s");
        assertFalse(spawner.isFinished());
        spawner.update(1f, g -> spawned.add(g.type()));
        assertEquals(3, spawned.size());
        assertTrue(spawner.isFinished());
    }

    @Test
    void longFrameSpawnsSeveralEnemies() {
        WaveSpawner spawner = new WaveSpawner(new Wave(List.of(new SpawnGroup(A, 5, 0.5f, 0f))));
        spawner.update(1.2f, g -> spawned.add(g.type())); // due at 0, 0.5, 1.0
        assertEquals(3, spawned.size());
    }

    @Test
    void waitsBetweenGroupsAndKeepsOrder() {
        WaveSpawner spawner = new WaveSpawner(new Wave(List.of(
                new SpawnGroup(A, 2, 1f, 0f),     // t = 0, 1
                new SpawnGroup(B, 1, 0f, 3f))));  // t = 1 + 3 = 4

        spawner.update(3.9f, g -> spawned.add(g.type()));
        assertEquals(List.of(A, A), spawned);
        spawner.update(0.2f, g -> spawned.add(g.type()));
        assertEquals(List.of(A, A, B), spawned);
        assertTrue(spawner.isFinished());

        spawner.update(10f, g -> spawned.add(g.type()));
        assertEquals(3, spawned.size(), "nothing more after the wave is finished");
    }
}
