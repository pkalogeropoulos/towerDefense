package io.github.pkalogerop.towerDefense.world;

import com.badlogic.gdx.math.Vector2;
import java.util.List;

/**
 * One enemy moving along a {@link Path}. Pure logic: no textures, no drawing.
 *
 * <p>Its place on the route is a single number, {@link #getDistanceTravelled()}; position and facing are
 * derived from it. That makes moving forward (speed × delta), being pushed back (knockback), and ranking
 * enemies by progress (tower targeting) all simple.
 */
public class Enemy {

    /** After a knockback, further knockbacks are ignored for this long, so Fear Towers can't lock a wave forever. */
    public static final float KNOCKBACK_IMMUNITY_SECONDS = 2f;
    /**
     * How fast a push plays out. Each update covers {@code 1 - e^(-PUSH_EASE * delta)} of the push still owed:
     * fast at first, then slowing down (ease-out). With 12, about 95% of the push happens in 0.25 s. The
     * exponential form makes the motion identical at any frame rate.
     */
    public static final float PUSH_EASE = 6f;
    /** After a snare ends, new snares are ignored for this long ("breaking free"), so Snare Towers can't pin a wave forever. */
    public static final float SNARE_IMMUNITY_SECONDS = 1f;
    /** Below this many world units still owed, the push finishes in one step instead of creeping forever. */
    private static final float PUSH_SNAP = 0.5f;

    private final EnemyType type;
    private final Path path;

    private final Vector2 position = new Vector2();
    /** How far along the path we are, in world units. */
    private float distanceTravelled;
    /** Facing direction in degrees (0 = right, 90 = up), for drawing. */
    private float angleDeg;
    private float hp;
    private boolean escaped;

    /** Current speed multiplier from a slow (1 = normal), and how long it still lasts. */
    private float slowFactor = 1f;
    private float slowSecondsLeft;
    /** Seconds until another knockback can affect this enemy. */
    private float knockbackCooldown;
    /** Push distance (world units) still to slide back. While above 0, the enemy slides back instead of walking. */
    private float pushRemaining;
    /** Seconds the enemy is still pinned by a net, and seconds until it can be netted again. */
    private float snareSecondsLeft;
    private float snareImmunityLeft;

    public Enemy(EnemyType type, Path path) {
        this.type = type;
        this.path = path;
        this.hp = type.maxHp();
        reposition();
    }

    /** Convenience for tests: builds a Path from waypoints. */
    public Enemy(EnemyType type, List<Vector2> waypoints) {
        this(type, new Path(waypoints));
    }

    /**
     * Moves {@code speed * delta} along the path (slower while slowed). Because the position is derived from
     * the distance, corners need no special handling: speed stays exact however large delta is.
     */
    public void update(float delta) {
        if (slowSecondsLeft > 0) {
            slowSecondsLeft -= delta;
            if (slowSecondsLeft <= 0) slowFactor = 1f;
        }
        if (knockbackCooldown > 0) knockbackCooldown -= delta;
        if (snareImmunityLeft > 0) snareImmunityLeft -= delta;
        // Time this frame the enemy is free to walk: a snare that ends mid-frame only holds it for part of it.
        float walkTime = delta;
        if (snareSecondsLeft > 0) {
            float held = Math.min(snareSecondsLeft, delta);
            snareSecondsLeft -= held;
            walkTime -= held;
            if (snareSecondsLeft <= 0) snareImmunityLeft = SNARE_IMMUNITY_SECONDS; // broke free
        }
        if (escaped) return;

        if (pushRemaining > 0) {
            slideBack(delta); // a netted enemy can still be shoved back
            return; // being shoved back: no walking forward this frame
        }
        if (walkTime <= 0) return; // pinned for the whole frame
        distanceTravelled += type.speed() * slowFactor * walkTime;
        if (distanceTravelled >= path.length()) {
            distanceTravelled = path.length();
            escaped = true;
        }
        reposition();
    }

    /** One frame of a knockback: covers part of the remaining push (ease-out), never before the path start. */
    private void slideBack(float delta) {
        float step = pushRemaining * (1f - (float) Math.exp(-PUSH_EASE * delta));
        if (pushRemaining - step < PUSH_SNAP) step = pushRemaining;
        pushRemaining -= step;
        distanceTravelled -= step;
        if (distanceTravelled <= 0f) { // reached the start of the path: the rest of the push is lost
            distanceTravelled = 0f;
            pushRemaining = 0f;
        }
        reposition();
    }

    private void reposition() {
        path.pointAt(distanceTravelled, position);
        angleDeg = path.angleAt(distanceTravelled);
    }

    /** Armor reduces every hit by a flat amount, but a hit always does at least 1 damage. */
    public void takeDamage(float amount) {
        if (amount <= 0) return;
        hp -= Math.max(1f, amount - type.armor());
    }

    /**
     * Slows to {@code factor} × speed for {@code seconds}. Slows don't stack: the strongest one wins, and an
     * equally strong one only refreshes the duration.
     */
    public void applySlow(float factor, float seconds) {
        if (factor < slowFactor) {
            slowFactor = factor;
            slowSecondsLeft = seconds;
        } else if (factor == slowFactor) {
            slowSecondsLeft = Math.max(slowSecondsLeft, seconds);
        }
    }

    /**
     * Starts a push of {@code distance} world units back along the path. The enemy doesn't jump: over the next
     * updates it slides back (see {@link #PUSH_EASE}), never before the start of the path.
     * Returns false if nothing happened: immune type, still in the immunity window, or already escaped.
     */
    public boolean pushBack(float distance) {
        if (type.knockbackImmune() || knockbackCooldown > 0 || escaped || distance <= 0) return false;
        pushRemaining = distance;
        knockbackCooldown = KNOCKBACK_IMMUNITY_SECONDS;
        return true;
    }

    /**
     * Pins the enemy in place for {@code seconds}. Snares don't stack: a new one only extends the timer to the
     * longer of the two. Returns false if nothing happened: immune type, just broke free, or already escaped.
     */
    public boolean applySnare(float seconds) {
        if (type.snareImmune() || snareImmunityLeft > 0 || escaped || seconds <= 0) return false;
        snareSecondsLeft = Math.max(snareSecondsLeft, seconds);
        return true;
    }

    public boolean isSnared() {
        return snareSecondsLeft > 0;
    }

    /** Seconds until the net breaks (0 when free); the view fades the net out at the end. */
    public float getSnareSecondsLeft() {
        return snareSecondsLeft;
    }

    /** True while sliding back from a knockback (the view draws skid dust). */
    public boolean isBeingPushed() {
        return pushRemaining > 0;
    }

    public boolean isDead() {
        return hp <= 0;
    }

    /** True once the enemy has reached the end of its path (the player loses lives). */
    public boolean hasEscaped() {
        return escaped;
    }

    public boolean isFlying() {
        return type.flying();
    }

    public boolean isSlowed() {
        return slowFactor < 1f;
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

    /** Distance still to go before escaping. Towers target the smallest: the most urgent enemy, on any path. */
    public float getDistanceRemaining() {
        return path.length() - distanceTravelled;
    }

    public float getAngleDeg() {
        return angleDeg;
    }

    public float getHp() {
        return hp;
    }
}
