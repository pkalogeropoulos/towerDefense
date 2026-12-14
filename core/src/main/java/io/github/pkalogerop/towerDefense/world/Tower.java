package io.github.pkalogerop.towerDefense.world;

import static io.github.pkalogerop.towerDefense.TowerDefenseGame.TILE_SIZE;

import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import java.util.List;
import java.util.function.Consumer;

/**
 * A tower standing on one tile: picks a target, turns towards it, and fires on a cooldown.
 * Its combat stats come from its current level; {@link GameWorld} handles the gold for upgrades and sales.
 */
public class Tower {

    /** Share of the gold spent on a tower that selling it gives back, in percent. */
    public static final int SELL_REFUND_PERCENT = 70;
    /** The turret only fires when it points within this many degrees of its target. */
    public static final float AIM_TOLERANCE_DEG = 10f;

    private final TowerType type;
    private final int col;
    private final int row;
    private final Vector2 position;

    /** 0-based index into {@code type.levels()}. */
    private int levelIndex;
    /** Gold spent on this tower so far: build cost plus every upgrade. */
    private int totalInvested;

    /** Seconds until the next shot is allowed. */
    private float cooldown;
    /**
     * Direction the turret faces, in degrees (0 = right, 90 = up), always kept in [-180, 180).
     * Starts facing up, like the sprite. It only changes by turning, never by jumping.
     */
    private float aimDeg = 90f;
    private Enemy target;

    public Tower(TowerType type, int col, int row) {
        this.type = type;
        this.col = col;
        this.row = row;
        this.position = new Vector2(col * TILE_SIZE + TILE_SIZE / 2f, row * TILE_SIZE + TILE_SIZE / 2f);
        this.totalInvested = type.buildCost();
    }

    /**
     * Moves to the next level. Package-private: only {@link GameWorld} calls this, after taking the gold,
     * so the UI can never upgrade a tower for free.
     */
    void upgrade() {
        if (isMaxLevel()) throw new IllegalStateException(type.id() + " is already at max level");
        levelIndex++;
        totalInvested += currentLevel().cost();
    }

    public boolean isMaxLevel() {
        return levelIndex == type.levels().size() - 1;
    }

    /** Gold needed for the next level. Only valid when not {@link #isMaxLevel()}. */
    public int upgradeCost() {
        if (isMaxLevel()) throw new IllegalStateException(type.id() + " is already at max level");
        return type.levels().get(levelIndex + 1).cost();
    }

    /**
     * Gold returned when sold: {@value #SELL_REFUND_PERCENT}% of everything spent, rounded down.
     * Integer math on purpose: gold is a whole number, so we keep it out of floating point entirely and the
     * result is exact by construction (no need to reason about how 0.7f is stored in binary).
     */
    public int sellValue() {
        return totalInvested * SELL_REFUND_PERCENT / 100;
    }

    private TowerType.Level currentLevel() {
        return type.levels().get(levelIndex);
    }

    /** 1-based level for display. */
    public int getLevel() {
        return levelIndex + 1;
    }

    public float range() {
        return currentLevel().range();
    }

    public float fireRate() {
        return currentLevel().fireRate();
    }

    public float damage() {
        return currentLevel().damage();
    }

    /**
     * Picks a target, turns towards it at the type's turn speed, and fires when the cooldown allows and
     * the turret is facing the target. Without a target the turret simply stays where it was.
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
        float wantedDeg = MathUtils.atan2(t.y - position.y, t.x - position.x) * MathUtils.radiansToDegrees;
        float remaining = turnTowards(wantedDeg, delta);

        if (Math.abs(remaining) > AIM_TOLERANCE_DEG) {
            // Still turning: can't fire yet, and (like when idle) must not bank shots meanwhile.
            if (cooldown < 0) cooldown = 0;
            return;
        }

        if (cooldown <= 0) {
            // The hit (damage, splash, slow, knockback) is copied into the projectile now: upgrading the tower
            // later doesn't change shots that are already in the air.
            fire.accept(new Projectile(type, Projectile.Hit.of(currentLevel()), position, target));
            cooldown += 1f / fireRate(); // += keeps leftover time, so the fire rate stays exact
        }
    }

    /**
     * Rotates {@link #aimDeg} towards {@code wantedDeg} by at most {@code turnSpeed * delta} degrees,
     * taking the SHORTEST way round: from 170 to -170 it turns 20 degrees through 180, not 340 back
     * through 0. Returns the angle still left to turn (0 when facing the target).
     */
    private float turnTowards(float wantedDeg, float delta) {
        float diff = wrapDeg(wantedDeg - aimDeg);        // in [-180, 180): signed shortest turn
        float maxStep = type.turnSpeed() * delta;
        float step = MathUtils.clamp(diff, -maxStep, maxStep);
        aimDeg = wrapDeg(aimDeg + step);
        return diff - step;
    }

    /** Brings any angle into [-180, 180). Java's % keeps the sign of the left side, hence the double %. */
    static float wrapDeg(float deg) {
        return ((deg + 180f) % 360f + 360f) % 360f - 180f;
    }

    /**
     * "First" strategy: among enemies in range, the one closest to its exit, i.e. with the least distance LEFT.
     * (Not "the one that walked furthest": with several paths of different lengths, e.g. a 21-tile air lane
     * next to a 42-tile road, distance walked would make towers ignore planes about to escape.)
     * Range is compared with SQUARED distances (dst2): same result as dst() but without a square root.
     */
    private Enemy findTarget(List<Enemy> enemies) {
        float rangeSq = range() * range();
        Enemy best = null;
        for (Enemy enemy : enemies) {
            if (enemy.isDead() || enemy.hasEscaped() || !type.canTarget(enemy)) continue; // e.g. Cannons can't hit aircraft
            if (position.dst2(enemy.getPosition()) > rangeSq) continue;
            if (best == null || enemy.getDistanceRemaining() < best.getDistanceRemaining()) best = enemy;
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
