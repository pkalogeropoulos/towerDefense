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
    private static final TowerType TEST_TOWER = TestTypes.tower("test", 100f, 2f, 1f, 1000f);
    private static final EnemyType WALKER = TestTypes.enemy("walker", 10, 100f, 1, 0);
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
    void upgradeAppliesNewStatsButShotsInFlightKeepTheirDamage() {
        TowerType twoLevels = new TowerType("two", "Two", 1000f, TestTypes.INSTANT_TURN, List.of(
                new TowerType.Level(0, 100f, 2f, 1f),
                new TowerType.Level(0, 150f, 4f, 5f)), "", "", "", "");
        Tower upgradable = new Tower(twoLevels, 0, 0);
        Enemy enemy = enemyAfter(0.5f);

        upgradable.update(0.01f, List.of(enemy), shots::add); // fires one shot with level-1 damage
        assertEquals(1, shots.size());

        upgradable.upgrade();
        assertEquals(2, upgradable.getLevel());
        assertEquals(5f, upgradable.damage(), 0.001f);
        assertEquals(150f, upgradable.range(), 0.001f);

        shots.get(0).update(1f); // the old shot lands
        assertEquals(9f, enemy.getHp(), 0.001f, "the shot fired before the upgrade deals level-1 damage");
    }

    // ------------------------------------------------------------------------------------- turning

    /** Turns 90 degrees per second: slow enough to observe. */
    private static final TowerType SLOW_TURNER = TestTypes.tower("slow", 100f, 2f, 1f, 1000f, 90f);

    /** A (never moving) enemy 50 units from the tower centre (32, 32), in the given direction. */
    private static Enemy enemyAt(float angleDeg) {
        float x = 32 + 50 * com.badlogic.gdx.math.MathUtils.cosDeg(angleDeg);
        float y = 32 + 50 * com.badlogic.gdx.math.MathUtils.sinDeg(angleDeg);
        return new Enemy(WALKER, List.of(new Vector2(x, y), new Vector2(5000, 5000)));
    }

    private void run(Tower t, float seconds, List<Enemy> enemies) {
        for (int i = 0; i < Math.round(seconds * 100); i++) t.update(0.01f, enemies, shots::add);
    }

    @Test
    void turnsSmoothlyAndOnlyFiresWhenAimed() {
        Tower slow = new Tower(SLOW_TURNER, 0, 0);       // starts facing up (90)
        List<Enemy> right = List.of(enemyAt(0f));       // target straight to the right (0)

        run(slow, 0.5f, right);
        assertEquals(45f, slow.getAimDeg(), 0.01f, "half way after 0.5 s at 90 deg/s");
        assertEquals(0, shots.size(), "45 degrees off: no shooting yet");

        run(slow, 0.5f, right);
        assertEquals(0f, slow.getAimDeg(), 0.01f);
        assertEquals(1, shots.size(), "fired once it was within the aim tolerance");
    }

    @Test
    void keepsItsAngleWhenTheTargetIsGoneAndTurnsFromThere() {
        Tower slow = new Tower(SLOW_TURNER, 0, 0);
        run(slow, 2f, List.of(enemyAt(0f)));            // now facing right (0)
        run(slow, 1f, List.of());                       // target gone (killed)
        assertEquals(0f, slow.getAimDeg(), 0.01f, "stays where the last target was");

        run(slow, 0.5f, List.of(enemyAt(90f)));         // new target straight up
        assertEquals(45f, slow.getAimDeg(), 0.01f, "turns smoothly from 0, no jump");
    }

    @Test
    void takesTheShortestWayRound() {
        // libGDX's MathUtils sin/cos/atan2 are fast approximations (lookup tables), so an enemy placed at
        // 170 degrees measures as ~169.97. Hence the 0.1 degree tolerance here.
        float eps = 0.1f;
        Tower slow = new Tower(SLOW_TURNER, 0, 0);
        run(slow, 1f, List.of(enemyAt(170f)));          // 90 -> 170
        assertEquals(170f, slow.getAimDeg(), eps);

        run(slow, 0.1f, List.of(enemyAt(-170f)));       // 20 degrees away through 180, 340 the other way
        assertEquals(179f, slow.getAimDeg(), eps, "turned +9 through 180, not -9 back towards 0");
        run(slow, 0.2f, List.of(enemyAt(-170f)));
        assertEquals(-170f, slow.getAimDeg(), eps);
    }

    @Test
    void wrapsAnglesIntoMinus180To180() {
        assertEquals(-170f, Tower.wrapDeg(190f), 0.001f);
        assertEquals(170f, Tower.wrapDeg(-190f), 0.001f);
        assertEquals(-180f, Tower.wrapDeg(180f), 0.001f);
        assertEquals(10f, Tower.wrapDeg(730f), 0.001f);
        assertEquals(0f, Tower.wrapDeg(0f), 0.001f);
    }

    @Test
    void doesNotBankShotsWhileIdle() {
        run(10f, List.of());                             // 10 s with nothing to shoot
        run(0.3f, List.of(enemyAfter(0.5f)));            // then an enemy for 0.3 s
        assertEquals(1, shots.size(), "one shot, not a burst of 20");
    }
}
