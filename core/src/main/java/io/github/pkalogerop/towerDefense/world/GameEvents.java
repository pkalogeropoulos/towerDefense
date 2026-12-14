package io.github.pkalogerop.towerDefense.world;

/**
 * Things that HAPPEN in the game, announced by {@link GameWorld} as they occur (the observer pattern).
 *
 * <p>The world only announces; it doesn't know or care who listens. The GameScreen listens to play sounds
 * and show effects, so audio and visuals stay entirely outside the game rules. Tests listen too, to check
 * that the right things happen at the right moment.
 *
 * <p>Every method has an empty default, so a listener only overrides what it is interested in.
 */
public interface GameEvents {

    /** Listener that ignores everything: the default, so the world never has to check for null. */
    GameEvents NONE = new GameEvents() {
    };

    /** {@code tower} just fired {@code projectile}; the tower is facing its target. */
    default void shotFired(Tower tower, Projectile projectile) {
    }

    /**
     * {@code projectile} reached its (still valid) target and dealt damage, or, for splash projectiles,
     * exploded ({@code projectile.getHit().splashRadius() > 0}).
     */
    default void projectileHit(Projectile projectile) {
    }

    /** {@code enemy} was knocked back along its path (Fear Tower). */
    default void enemyPushedBack(Enemy enemy) {
    }

    /** {@code enemy} died; the player was paid {@code enemy.getType().reward()}. */
    default void enemyKilled(Enemy enemy) {
    }

    /** {@code enemy} walked off the end of the path; the player lost {@code enemy.getType().livesCost()} lives. */
    default void enemyEscaped(Enemy enemy) {
    }

    default void towerBuilt(Tower tower) {
    }

    default void towerUpgraded(Tower tower) {
    }

    /** {@code tower} was removed and {@code refund} gold paid back. */
    default void towerSold(Tower tower, int refund) {
    }

    /** Wave {@code waveNumber} (1-based) started. */
    default void waveStarted(int waveNumber) {
    }

    /** Wave {@code waveNumber} was fully cleared and {@code bonus} gold paid. */
    default void waveCleared(int waveNumber, int bonus) {
    }

    default void gameWon() {
    }

    default void gameLost() {
    }
}
