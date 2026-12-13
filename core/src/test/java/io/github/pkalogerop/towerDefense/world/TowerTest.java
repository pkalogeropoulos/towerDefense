package io.github.pkalogerop.towerDefense.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import com.badlogic.gdx.math.Vector2;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class TowerTest {

    /** Range 100, 2 shots per second. */
    private static final TowerType TEST_TOWER = new TowerType("test", "Test", 100f, 2f, 1f, 1000f, "", "", "");
    private static final EnemyType WALKER = new EnemyType("walker", 10, 100f, 1, List.of());
    /** A straight road through the tower's tile: the tower at (0,0) has its centre at (32, 32). */
    private static final List<Vector2> ROAD = List.of(new Vector2(0, 32), new Vector2(2000, 32));

    private final Tower tower = new Tower(TEST_TOWER, 0, 0);
    private final List<Projectile> shots = new ArrayList<>();

    /** An enemy that has walked {@code seconds * 100} units along the road. */
    private static Enemy enemyAfter(float seconds) {
        Enemy enemy = new Enemy(WALKER, ROAD);
        enemy.update(seconds);
        return enemy;
    }

    private void run(float seconds, List<Enemy> enemies) {
        for (int i = 0; i < Math.round(seconds * 100); i++) tower.update(0.01f, enemies, shots::add);
    }

    @Test
    void targetsTheEnemyFurthestAlongThePathWithinRange() {
        Enemy behind = enemyAfter(0.5f);   // x = 50, in range
        Enemy ahead = enemyAfter(0.8f);    // x = 80, in range, further along
        Enemy farAway = enemyAfter(5f);    // x = 500, furthest along but out of range
        tower.update(0.01f, List.of(behind, farAway, ahead), shots::add);
        assertSame(ahead, tower.getTarget());
        assertEquals(0f, tower.getAimDeg(), 0.001f, "enemy is straight to the right");
    }

    @Test
    void doesNothingWithoutEnemiesInRange() {
        tower.update(0.01f, List.of(enemyAfter(5f)), shots::add);
        assertNull(tower.getTarget());
        assertEquals(0, shots.size());
    }

    @Test
    void firesAtTheConfiguredRate() {
        List<Enemy> enemies = List.of(enemyAfter(0.5f)); // stays put: we never update it
        run(0.95f, enemies);
        assertEquals(2, shots.size(), "shots at t=0 and t=0.5");
        run(0.5f, enemies);
        assertEquals(3, shots.size(), "third shot at t=1.0");
    }

    @Test
    void doesNotBankShotsWhileIdle() {
        run(10f, List.of());                             // 10 s with nothing to shoot
        run(0.3f, List.of(enemyAfter(0.5f)));            // then an enemy for 0.3 s
        assertEquals(1, shots.size(), "one shot, not a burst of 20");
    }
}
