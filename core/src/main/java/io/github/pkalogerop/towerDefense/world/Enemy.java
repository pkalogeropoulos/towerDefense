package io.github.pkalogerop.towerDefense.world;

import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import java.util.List;

/** One enemy walking along the level's path. Pure logic: no textures, no drawing. */
public class Enemy {

    private final EnemyType type;
    private final List<Vector2> path;

    private final Vector2 position = new Vector2();
    /** Index of the waypoint we are walking towards. */
    private int target = 1;
    /** Total distance walked since spawning. Towers use it: largest = closest to the exit. */
    private float distanceTravelled;
    /** Facing direction in degrees (0 = right, 90 = up), for drawing. */
    private float angleDeg;
    private float hp;
    private boolean escaped;

    public Enemy(EnemyType type, List<Vector2> path) {
        if (path.size() < 2) throw new IllegalArgumentException("path needs at least 2 points");
        this.type = type;
        this.path = path;
        this.hp = type.maxHp();
        position.set(path.get(0));
        faceTarget();
    }

    /**
     * Moves {@code speed * delta} along the path. Any distance left over after reaching a waypoint is
     * carried on towards the next one, so speed stays exact even around corners and with large deltas.
     */
    public void update(float delta) {
        float toMove = type.speed() * delta;
        while (toMove > 0 && !escaped) {
            Vector2 next = path.get(target);
            float dist = position.dst(next);
            if (toMove < dist) {
                // Not reaching the waypoint this frame: move part of the way.
                position.x += (next.x - position.x) / dist * toMove;
                position.y += (next.y - position.y) / dist * toMove;
                distanceTravelled += toMove;
                toMove = 0;
            } else {
                // Reach the waypoint and keep the leftover distance for the next segment.
                position.set(next);
                distanceTravelled += dist;
                toMove -= dist;
                target++;
                if (target >= path.size()) {
                    escaped = true;
                } else {
                    faceTarget();
                }
            }
        }
    }

    private void faceTarget() {
        Vector2 next = path.get(target);
        angleDeg = MathUtils.atan2(next.y - position.y, next.x - position.x) * MathUtils.radiansToDegrees;
    }

    public void takeDamage(float amount) {
        hp -= amount;
    }

    public boolean isDead() {
        return hp <= 0;
    }

    /** True once the enemy has walked past the last waypoint (the player loses lives). */
    public boolean hasEscaped() {
        return escaped;
    }

    public EnemyType getType() {
        return type;
    }

    /** Current position in world units. Do not modify the returned vector. */
    public Vector2 getPosition() {
        return position;
    }

    public float getDistanceTravelled() {
        return distanceTravelled;
    }

    public float getAngleDeg() {
        return angleDeg;
    }

    public float getHp() {
        return hp;
    }
}
