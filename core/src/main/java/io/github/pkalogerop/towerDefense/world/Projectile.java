package io.github.pkalogerop.towerDefense.world;

import com.badlogic.gdx.math.Vector2;

/**
 * A homing shot: every frame it flies towards its target's current position, so it always hits.
 *
 * <p>The tricky case: the target can die (another shot landed first) or escape while this projectile is
 * still flying. We still hold a reference to that enemy, but it is no longer in the game. Then the
 * projectile flies to the target's last known position and disappears WITHOUT dealing damage.
 */
public class Projectile {

    private final TowerType source;
    private final float damage;
    private final Enemy target;
    private final Vector2 position;
    /** Where we are flying to: the target's position, frozen once the target is gone. */
    private final Vector2 destination;
    private boolean done;
    /** True if this projectile arrived while its target was still valid, i.e. it dealt damage. */
    private boolean hit;

    public Projectile(TowerType source, float damage, Vector2 start, Enemy target) {
        this.source = source;
        this.damage = damage;
        this.target = target;
        this.position = new Vector2(start);
        this.destination = new Vector2(target.getPosition());
    }

    public void update(float delta) {
        if (done) return;
        boolean targetValid = isTargetValid();
        if (targetValid) destination.set(target.getPosition());

        float step = source.projectileSpeed() * delta;
        float dist = position.dst(destination);
        if (step >= dist) {
            position.set(destination);
            done = true;
            if (targetValid) {
                target.takeDamage(damage);
                hit = true;
            }
        } else {
            position.x += (destination.x - position.x) / dist * step;
            position.y += (destination.y - position.y) / dist * step;
        }
    }

    private boolean isTargetValid() {
        return !target.isDead() && !target.hasEscaped();
    }

    /** True if the projectile hit its target (only ever true once it is {@link #isDone()}). */
    public boolean hasHit() {
        return hit;
    }

    /** True once the projectile has arrived (hit or fizzled); it should then be removed. */
    public boolean isDone() {
        return done;
    }

    public TowerType getSource() {
        return source;
    }

    /** Current position in world units. Do not modify the returned vector. */
    public Vector2 getPosition() {
        return position;
    }
}
