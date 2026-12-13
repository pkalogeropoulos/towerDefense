package io.github.pkalogerop.towerDefense.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.badlogic.gdx.math.Vector2;
import io.github.pkalogerop.towerDefense.world.Wave.SpawnGroup;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** The world announces what happens, exactly once, at the right moment, and nothing for refused actions. */
class GameEventsTest {

    /** Records every event as a short string, in order. */
    private static final class Recorder implements GameEvents {
        final List<String> log = new ArrayList<>();

        @Override public void shotFired(Tower tower, Projectile projectile) { log.add("shot:" + tower.getType().id()); }
        @Override public void projectileHit(Projectile projectile) { log.add("hit"); }
        @Override public void enemyKilled(Enemy enemy) { log.add("killed:" + enemy.getType().id() + "+" + enemy.getType().reward()); }
        @Override public void enemyEscaped(Enemy enemy) { log.add("escaped:" + enemy.getType().id()); }
        @Override public void towerBuilt(Tower tower) { log.add("built:" + tower.getType().id()); }
        @Override public void towerUpgraded(Tower tower) { log.add("upgraded:" + tower.getLevel()); }
        @Override public void towerSold(Tower tower, int refund) { log.add("sold:+" + refund); }
        @Override public void waveStarted(int waveNumber) { log.add("waveStarted:" + waveNumber); }
        @Override public void waveCleared(int waveNumber, int bonus) { log.add("waveCleared:" + waveNumber + "+" + bonus); }
        @Override public void gameWon() { log.add("won"); }
        @Override public void gameLost() { log.add("lost"); }

        long count(String prefix) {
            return log.stream().filter(e -> e.startsWith(prefix)).count();
        }
    }

    private static final BuildArea ANYWHERE = (col, row) -> true;
    /** Along row 0 (y = 32), 640 units: 6.4 s to walk at 100 units/s. */
    private static final List<Vector2> ROAD = List.of(new Vector2(0, 32), new Vector2(640, 32));
    private static final EnemyType GRUNT = TestTypes.enemy("grunt", 10, 100f, 1, 5);
    private static final EnemyType BOSS = TestTypes.enemy("boss", 10, 100f, 50, 0);

    private final Recorder recorder = new Recorder();

    private GameWorld world(List<Wave> waves, int gold) {
        GameWorld world = new GameWorld(ROAD, ANYWHERE, waves, 10, gold, 30);
        world.setEvents(recorder);
        return world;
    }

    private static Wave wave(EnemyType type, int count) {
        return new Wave(List.of(new SpawnGroup(type, count, 0.1f, 0f)));
    }

    private static void run(GameWorld world, float seconds) {
        for (float t = 0; t < seconds; t += 1 / 60f) world.update(1 / 60f);
    }

    @Test
    void combatAnnouncesShotsHitsKillsAndTheWin() {
        // One-shot-kills tower (10 damage) next to the road.
        TowerType killer = TestTypes.tower("killer", 200f, 1f, 10f, 2000f);
        GameWorld world = world(List.of(wave(GRUNT, 2)), 0);
        world.buildTower(killer, 5, 1);
        world.startNextWave();
        run(world, 10);

        assertEquals(List.of("built:killer", "waveStarted:1"), recorder.log.subList(0, 2));
        assertEquals(2, recorder.count("shot:killer"), "one shot per grunt");
        assertEquals(2, recorder.count("hit"));
        assertEquals(2, recorder.count("killed:grunt+5"), "kill events carry the reward");
        assertEquals(0, recorder.count("escaped"));
        // The wave-cleared bonus comes before the win, and both only once.
        int cleared = recorder.log.indexOf("waveCleared:1+30");
        assertTrue(cleared >= 0);
        assertEquals("won", recorder.log.get(cleared + 1));
        assertEquals(1, recorder.count("won"));
    }

    @Test
    void escapesAndDefeatAreAnnounced() {
        GameWorld world = world(List.of(wave(BOSS, 1)), 0); // one boss costs 50 lives > 10
        world.startNextWave();
        run(world, 10);
        assertEquals(List.of("waveStarted:1", "escaped:boss", "lost"), recorder.log);
    }

    @Test
    void economyActionsAreAnnounced() {
        TowerType gun = new TowerType("gun", "Gun", 500f, 500f, List.of(
                new TowerType.Level(50, 100f, 1f, 1f), new TowerType.Level(40, 100f, 1f, 1f)), "", "", "", "");
        GameWorld world = world(List.of(wave(GRUNT, 1)), 200);
        world.buildTower(gun, 5, 5);
        world.upgradeTower(world.towerAt(5, 5));
        world.sellTower(world.towerAt(5, 5)); // invested 90 -> +63
        assertEquals(List.of("built:gun", "upgraded:2", "sold:+63"), recorder.log);
    }

    @Test
    void refusedActionsAnnounceNothing() {
        TowerType expensive = new TowerType("big", "Big", 500f, 500f, List.of(
                new TowerType.Level(500, 100f, 1f, 1f)), "", "", "", "");
        GameWorld world = world(List.of(wave(GRUNT, 1)), 100);
        assertFalse(world.buildTower(expensive, 5, 5), "can't afford");
        world.startNextWave();
        assertFalse(world.startNextWave(), "already running");
        assertEquals(List.of("waveStarted:1"), recorder.log);
    }
}
