package io.github.pkalogerop.towerDefense.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.badlogic.gdx.math.Vector2;
import io.github.pkalogerop.towerDefense.world.GameWorld.State;
import io.github.pkalogerop.towerDefense.world.Wave.SpawnGroup;
import java.util.List;
import org.junit.jupiter.api.Test;

class GameWorldTest {

    /** 100 units long, walked at 100 units/s: an enemy escapes 1 second after spawning. */
    private static final List<Vector2> PATH = List.of(new Vector2(0, 0), new Vector2(100, 0));
    private static final EnemyType GRUNT = TestTypes.enemy("grunt", 10, 100f, 1, 5);
    private static final EnemyType BOSS = TestTypes.enemy("boss", 10, 100f, 5, 50);
    private static final BuildArea ANYWHERE = (col, row) -> true;

    private static Wave wave(EnemyType type, int count) {
        return new Wave(List.of(new SpawnGroup(type, count, 0.1f, 0f)));
    }

    /** Advances the world in small 1/60 s steps, like the real game loop. */
    private static void run(GameWorld world, float seconds) {
        for (float t = 0; t < seconds; t += 1 / 60f) world.update(1 / 60f);
    }

    @Test
    void nothingHappensBeforeTheFirstWave() {
        GameWorld world = new GameWorld(PATH, ANYWHERE, List.of(wave(GRUNT, 3)), 10, 0, 0);
        run(world, 5);
        assertEquals(State.BETWEEN_WAVES, world.getState());
        assertTrue(world.getEnemies().isEmpty());
        assertEquals(0, world.getWaveNumber());
    }

    @Test
    void escapedEnemiesCostLives() {
        GameWorld world = new GameWorld(PATH, ANYWHERE, List.of(wave(GRUNT, 3), wave(GRUNT, 1)), 10, 0, 0);
        assertTrue(world.startNextWave());
        assertEquals(State.WAVE_RUNNING, world.getState());
        run(world, 0.5f);
        assertEquals(3, world.getEnemies().size(), "all 3 spawned, none escaped yet");

        run(world, 2);
        assertEquals(7, world.getLives());
        assertTrue(world.getEnemies().isEmpty());
        assertEquals(State.BETWEEN_WAVES, world.getState(), "wave cleared, more waves to come");
    }

    @Test
    void cannotStartAWaveWhileOneIsRunning() {
        GameWorld world = new GameWorld(PATH, ANYWHERE, List.of(wave(GRUNT, 1), wave(GRUNT, 1)), 10, 0, 0);
        assertTrue(world.startNextWave());
        assertFalse(world.startNextWave());
        assertEquals(1, world.getWaveNumber());
    }

    @Test
    void clearingTheLastWaveWins() {
        GameWorld world = new GameWorld(PATH, ANYWHERE, List.of(wave(GRUNT, 1), wave(GRUNT, 1)), 10, 0, 0);
        world.startNextWave();
        run(world, 2);
        world.startNextWave();
        run(world, 2);
        assertEquals(State.WON, world.getState());
        assertEquals(8, world.getLives());
        assertFalse(world.startNextWave());
    }

    @Test
    void losingAllLivesLoses() {
        GameWorld world = new GameWorld(PATH, ANYWHERE, List.of(wave(BOSS, 3)), 10, 0, 0); // 3 x 5 lives > 10
        world.startNextWave();
        run(world, 3);
        assertEquals(State.LOST, world.getState());
        assertEquals(0, world.getLives(), "never shown as negative");
    }

    @Test
    void enemiesKilledBeforeEscapingCostNothing() {
        GameWorld world = new GameWorld(PATH, ANYWHERE, List.of(wave(GRUNT, 1)), 10, 0, 0);
        world.startNextWave();
        world.update(0.1f);
        world.getEnemies().get(0).takeDamage(100);
        world.update(0.01f);
        assertTrue(world.getEnemies().isEmpty());
        assertEquals(10, world.getLives());
        assertEquals(State.WON, world.getState());
    }

    @Test
    void buildsOnlyOnFreeBuildableTiles() {
        BuildArea notColumn3 = (col, row) -> col != 3;
        TowerType a = TestTypes.tower("a", 100f, 1f, 1f, 100f);
        TowerType b = TestTypes.tower("b", 100f, 1f, 1f, 100f);
        GameWorld world = new GameWorld(PATH, notColumn3, List.of(wave(GRUNT, 1)), 10, 1000, 0);

        assertFalse(world.buildTower(a, 3, 0), "blocked tile");
        assertTrue(world.buildTower(a, 2, 0));
        assertFalse(world.canBuild(2, 0));
        assertFalse(world.buildTower(b, 2, 0), "occupied tile");
        assertEquals(1, world.getTowers().size());
        assertEquals(a, world.towerAt(2, 0).getType());
    }

    @Test
    void towerKillsEnemyBeforeItEscapes() {
        // A long road along row 0 (6.4 s to walk) and a strong tower right next to it.
        List<Vector2> road = List.of(new Vector2(0, 32), new Vector2(640, 32));
        TowerType strong = TestTypes.tower("strong", 200f, 5f, 5f, 2000f);
        GameWorld world = new GameWorld(road, ANYWHERE, List.of(wave(GRUNT, 3)), 10, 0, 0);
        assertTrue(world.buildTower(strong, 5, 1));

        world.startNextWave();
        run(world, 10);

        assertEquals(State.WON, world.getState());
        assertEquals(10, world.getLives(), "nothing escaped");
        assertTrue(world.getProjectiles().isEmpty(), "used projectiles are removed");
    }
}
