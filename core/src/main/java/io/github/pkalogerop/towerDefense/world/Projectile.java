package io.github.pkalogerop.towerDefense.world;

import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import java.util.List;
import java.util.function.Consumer;

/**
 * A homing shot: every frame it flies towards its target's current position.
 *
 * <p><b>Single-target</b> shots (no splash): if the target dies or escapes while the shot is flying, the shot
 * flies to the target's last known position and disappears WITHOUT dealing damage.
 * <p><b>Splash</b> shots (rockets) explode where they land in any case, hitting every valid enemy in the radius.
 *
 * <p>What a hit does is captured in {@link Hit} when the shot is fired, so upgrading the tower later doesn't
 * change shots that are already in the air.
 */
public class Projectile {

    /**
     * Everything a projectile does on impact.
     *
     * @param damage       HP removed (reduced by armor)
     * @param splashRadius 0 = only the target; otherwise every valid enemy within this many world units
     * @param slowFactor   1 = no slow
     * @param slowSeconds  duration of the slow
     * @param knockback    world units pushed back along the path; 0 = none
     */
    public record Hit(float damage, float splashRadius, float slowFactor, float slowSeconds, float knockback) {

        public static Hit of(TowerType.Level level) {
            return new Hit(level.damage(), level.splashRadius(), level.slowFactor(), level.slowSeconds(), level.knockback());
        }

        /** Plain damage, nothing else. */
        public static Hit damage(float damage) {
            return new Hit(damage, 0f, 1f, 0f, 0f);
        }
    }

    private final TowerType source;
    private final Hit hit;
    private final Enemy target;
    private final Vector2 position;
    /** Where we are flying to: the target's position, frozen once the target is gone. */
    private final Vector2 destination;
    /** Direction of flight in degrees, for drawing rockets nose-first. */
    private float angleDeg;
    private boolean done;
    /** True if this projectile hit something (single target: its target; splash: it exploded). */
    private boolean hitSomething;

    public Projectile(TowerType source, Hit hit, Vector2 start, Enemy target) {
        this.source = source;
        this.hit = hit;
        this.target = target;
        this.position = new Vector2(start);
        this.destination = new Vector2(target.getPosition());
        this.angleDeg = MathUtils.atan2(destination.y - start.y, destination.x - start.x) * MathUtils.radiansToDegrees;
    }

    /** Plain-damage shot (convenience for tests). */
    public Projectile(TowerType source, float damage, Vector2 start, Enemy target) {
        this(source, Hit.damage(damage), start, target);
    }

    /**
     * Flies one step; on arrival applies the hit.
     *
     * @param enemies  all enemies in the game (splash needs them); may be empty for single-target shots
     * @param onPushed told about every enemy that was actually knocked back (for effects and sounds)
     */
    public void update(float delta, List<Enemy> enemies, Consumer<Enemy> onPushed) {
        if (done) return;
        boolean targetValid = isValid(target);
        if (targetValid) destination.set(target.getPosition());

        float step = source.projectileSpeed() * delta;
        float dist = position.dst(destination);
        if (dist > 0) {
            angleDeg = MathUtils.atan2(destination.y - position.y, destination.x - position.x) * MathUtils.radiansToDegrees;
        }
        if (step < dist) {
            position.x += (destination.x - position.x) / dist * step;
            position.y += (destination.y - position.y) / dist * step;
            return;
        }

        position.set(destination);
        done = true;
        if (hit.splashRadius() > 0) {
            hitSomething = true; // rockets explode even if their target is already gone
            float r2 = hit.splashRadius() * hit.splashRadius();
            for (Enemy enemy : enemies) {
                if (isValid(enemy) && source.canTarget(enemy) && enemy.getPosition().dst2(position) <= r2) {
                    apply(enemy, onPushed);
                }
            }
        } else if (targetValid) {
            hitSomething = true;
            apply(target, onPushed);
        }
    }

    /** Single-target convenience (tests). */
    public void update(float delta) {
        update(delta, List.of(), e -> { });
    }

    private void apply(Enemy enemy, Consumer<Enemy> onPushed) {
        enemy.takeDamage(hit.damage());
        if (hit.slowFactor() < 1f) enemy.applySlow(hit.slowFactor(), hit.slowSeconds());
        if (hit.knockback() > 0 && enemy.pushBack(hit.knockback())) onPushed.accept(enemy);
    }

    private static boolean isValid(Enemy enemy) {
        return !enemy.isDead() && !enemy.hasEscaped();
    }

    /** True if the projectile hit (or, for splash, exploded); only ever true once it is {@link #isDone()}. */
    public boolean hasHit() {
        return hitSomething;
    }

    /** True once the projectile has arrived (hit or fizzled); it should then be removed. */
    public boolean isDone() {
        return done;
    }

    public TowerType getSource() {
        return source;
    }

    public Hit getHit() {
        return hit;
    }

    /** Current position in world units. Do not modify the returned vector. */
    public Vector2 getPosition() {
        return position;
    }

    public float getAngleDeg() {
        return angleDeg;
    }
}
