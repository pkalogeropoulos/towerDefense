package io.github.pkalogerop.towerDefense.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.badlogic.gdx.math.Vector2;
import java.util.List;
import org.junit.jupiter.api.Test;

class EnemyTest {

    private static final float EPS = 0.001f;
    /** 100 units/second makes the numbers easy to follow. */
    private static final EnemyType WALKER = new EnemyType("walker", 10, 100f, 2, List.of());

    /** An L-shaped path: 100 right, then 100 up, then 100 right. */
    private static final List<Vector2> PATH = List.of(
            new Vector2(0, 0), new Vector2(100, 0), new Vector2(100, 100), new Vector2(200, 100));

    @Test
    void movesSpeedTimesDelta() {
        Enemy enemy = new Enemy(WALKER, PATH);
        enemy.update(0.25f);
        assertPosition(25, 0, enemy);
        assertEquals(25, enemy.getDistanceTravelled(), EPS);
        assertEquals(0, enemy.getAngleDeg(), EPS); // facing right
    }

    @Test
    void carriesLeftoverDistancePastACorner() {
        Enemy enemy = new Enemy(WALKER, PATH);
        enemy.update(0.9f);  // at (90, 0)
        enemy.update(0.3f);  // 30 more: 10 to the corner + 20 up
        assertPosition(100, 20, enemy);
        assertEquals(120, enemy.getDistanceTravelled(), EPS);
        assertEquals(90, enemy.getAngleDeg(), EPS); // now facing up
    }

    @Test
    void largeDeltaPassesSeveralWaypoints() {
        Enemy enemy = new Enemy(WALKER, PATH);
        enemy.update(2.5f); // 250 units: both corners, then 50 along the last segment
        assertPosition(150, 100, enemy);
        assertFalse(enemy.hasEscaped());
    }

    @Test
    void escapesAtTheLastWaypointAndStops() {
        Enemy enemy = new Enemy(WALKER, PATH);
        enemy.update(10f); // way more than the 300-unit path
        assertTrue(enemy.hasEscaped());
        assertPosition(200, 100, enemy);
        assertEquals(300, enemy.getDistanceTravelled(), EPS);
    }

    @Test
    void diesWhenHpReachesZero() {
        Enemy enemy = new Enemy(WALKER, PATH);
        enemy.takeDamage(4);
        assertFalse(enemy.isDead());
        assertEquals(6, enemy.getHp(), EPS);
        enemy.takeDamage(6);
        assertTrue(enemy.isDead());
    }

    private static void assertPosition(float x, float y, Enemy enemy) {
        assertEquals(x, enemy.getPosition().x, EPS, "x");
        assertEquals(y, enemy.getPosition().y, EPS, "y");
    }
}
