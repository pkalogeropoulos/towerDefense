package io.github.pkalogerop.towerDefense.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.badlogic.gdx.math.Vector2;
import java.util.List;
import org.junit.jupiter.api.Test;

class ProjectileTest {

    /** Projectiles fly 1000 units/s and deal 3 damage. */
    private static final TowerType SHOOTER = new TowerType("shooter", "Shooter", 500f, 1f, 3f, 1000f, "", "", "");
    private static final EnemyType WALKER = new EnemyType("walker", 10, 100f, 1, List.of());
    /** The enemy starts at (100, 0); we only move it when a test wants it to. */
    private static final List<Vector2> ROAD = List.of(new Vector2(100, 0), new Vector2(1000, 0));

    @Test
    void fliesToTheTargetAndDealsDamage() {
        Enemy enemy = new Enemy(WALKER, ROAD);
        Projectile shot = new Projectile(SHOOTER, new Vector2(0, 0), enemy);

        shot.update(0.05f); // 50 of 100 units
        assertFalse(shot.isDone());
        assertEquals(10, enemy.getHp(), 0.001f);

        shot.update(0.06f); // arrives
        assertTrue(shot.isDone());
        assertEquals(7, enemy.getHp(), 0.001f);
    }

    @Test
    void followsAMovingTarget() {
        Enemy enemy = new Enemy(WALKER, ROAD);
        Projectile shot = new Projectile(SHOOTER, new Vector2(0, 0), enemy);
        enemy.update(0.5f); // enemy moves to (150, 0) before the shot arrives
        shot.update(0.2f);  // 200 units: enough to reach it
        assertTrue(shot.isDone());
        assertEquals(150, shot.getPosition().x, 0.001f);
        assertEquals(7, enemy.getHp(), 0.001f);
    }

    @Test
    void targetThatDiedInFlightTakesNoDamage() {
        Enemy enemy = new Enemy(WALKER, ROAD);
        Projectile shot = new Projectile(SHOOTER, new Vector2(0, 0), enemy);
        shot.update(0.05f);
        enemy.takeDamage(10); // another tower's shot landed first
        shot.update(1f);
        assertTrue(shot.isDone(), "the shot still finishes its flight and disappears");
        assertEquals(0, enemy.getHp(), 0.001f, "no extra damage to a dead enemy");
    }
}
