package io.github.pkalogerop.towerDefense.world;

import static io.github.pkalogerop.towerDefense.TowerDefenseGame.TILE_SIZE;

import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import java.util.List;
import java.util.function.Consumer;

/** A tower standing on one tile: picks a target, turns towards it, and fires on a cooldown. */
public class Tower {

    private final TowerType type;
    private final int col;
    private final int row;
    private final Vector2 position;

    /** Seconds until the next shot is allowed. */
    private float cooldown;
    /** Direction the turret faces, in degrees (0 = right, 90 = up). Starts facing up, like the sprite. */
    private float aimDeg = 90f;
    private Enemy target;

    public Tower(TowerType type, int col, int row) {
        this.type = type;
        this.col = col;
        this.row = row;
        this.position = new Vector2(col * TILE_SIZE + TILE_SIZE / 2f, row * TILE_SIZE + TILE_SIZE / 2f);
    }

    /**
     * Picks a target, turns towards it and fires when the cooldown allows.
     *
     * @param enemies the enemies currently in the game
     * @param fire    receives every projectile this tower fires
     */
    public void update(float delta, List<Enemy> enemies, Consumer<Projectile> fire) {
        target = findTarget(enemies);
        cooldown -= delta;

        if (target == null) {
            // Idle towers must not "bank" shots: otherwise after 10 s of waiting a tower would fire a burst
            // of 30 shots the moment an enemy arrives.
            if (cooldown < 0) cooldown = 0;
            return;
        }

        Vector2 t = target.getPosition();
        aimDeg = MathUtils.atan2(t.y - position.y, t.x - position.x) * MathUtils.radiansToDegrees;

        if (cooldown <= 0) {
            fire.accept(new Projectile(type, position, target));
            cooldown += 1f / type.fireRate(); // += keeps leftover time, so the fire rate stays exact
        }
    }

    /**
     * "First" strategy: among enemies in range, the one that has walked furthest (closest to the exit).
     * Range is compared with SQUARED distances (dst2): same result as dst() but without a square root.
     */
    private Enemy findTarget(List<Enemy> enemies) {
        float rangeSq = type.range() * type.range();
        Enemy best = null;
        for (Enemy enemy : enemies) {
            if (enemy.isDead() || enemy.hasEscaped()) continue;
            if (position.dst2(enemy.getPosition()) > rangeSq) continue;
            if (best == null || enemy.getDistanceTravelled() > best.getDistanceTravelled()) best = enemy;
        }
        return best;
    }

    public TowerType getType() {
        return type;
    }

    public int getCol() {
        return col;
    }

    public int getRow() {
        return row;
    }

    /** Centre of the tower's tile, in world units. Do not modify the returned vector. */
    public Vector2 getPosition() {
        return position;
    }

    public float getAimDeg() {
        return aimDeg;
    }

    /** Current target, or null. */
    public Enemy getTarget() {
        return target;
    }
}
