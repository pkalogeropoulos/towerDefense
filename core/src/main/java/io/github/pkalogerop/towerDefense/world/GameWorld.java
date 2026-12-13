package io.github.pkalogerop.towerDefense.world;

import com.badlogic.gdx.math.Vector2;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;

/**
 * The state of one game: enemies, towers, projectiles, lives, waves, and the rules connecting them.
 *
 * <p>This is the "model". It knows nothing about screens, textures or input. The GameScreen ("view")
 * calls {@link #update(float)} every frame and draws what it finds here. Because of that separation,
 * the rules can be unit-tested without opening a window.
 */
public class GameWorld {

    public enum State { BETWEEN_WAVES, WAVE_RUNNING, WON, LOST }

    private final List<Vector2> path;
    private final BuildArea buildArea;
    private final List<Wave> waves;
    private final List<Enemy> enemies = new ArrayList<>();
    private final List<Enemy> enemiesView = Collections.unmodifiableList(enemies);
    private final List<Tower> towers = new ArrayList<>();
    private final List<Tower> towersView = Collections.unmodifiableList(towers);
    private final List<Projectile> projectiles = new ArrayList<>();
    private final List<Projectile> projectilesView = Collections.unmodifiableList(projectiles);

    private int lives;
    /** Number of waves started so far (1-based number of the current/last wave). */
    private int wavesStarted;
    private WaveSpawner spawner;
    private State state = State.BETWEEN_WAVES;

    public GameWorld(List<Vector2> path, BuildArea buildArea, List<Wave> waves, int startingLives) {
        if (waves.isEmpty()) throw new IllegalArgumentException("a level needs at least one wave");
        this.path = path;
        this.buildArea = buildArea;
        this.waves = List.copyOf(waves);
        this.lives = startingLives;
    }

    /** Starts the next wave. Only allowed between waves; returns false (and does nothing) otherwise. */
    public boolean startNextWave() {
        if (state != State.BETWEEN_WAVES) return false;
        spawner = new WaveSpawner(waves.get(wavesStarted));
        wavesStarted++;
        state = State.WAVE_RUNNING;
        return true;
    }

    /** True if the tile accepts towers and has none yet. */
    public boolean canBuild(int col, int row) {
        return buildArea.isBuildable(col, row) && towerAt(col, row) == null;
    }

    /** Builds a tower if the tile allows it and the game is not over. Returns whether it was built. */
    public boolean buildTower(TowerType type, int col, int row) {
        if (state == State.WON || state == State.LOST || !canBuild(col, row)) return false;
        towers.add(new Tower(type, col, row));
        return true;
    }

    /** The tower on this tile, or null. */
    public Tower towerAt(int col, int row) {
        for (Tower tower : towers) {
            if (tower.getCol() == col && tower.getRow() == row) return tower;
        }
        return null;
    }

    /**
     * One step of the game. The order matters:
     * spawn, move enemies, towers aim and fire, projectiles fly and hit, then remove whatever is finished.
     * Removing last means that during one frame every system sees the same list of enemies.
     */
    public void update(float delta) {
        if (state == State.WON || state == State.LOST) return;

        if (spawner != null) spawner.update(delta, type -> enemies.add(new Enemy(type, path)));

        for (Enemy enemy : enemies) enemy.update(delta);
        for (Tower tower : towers) tower.update(delta, enemiesView, projectiles::add);
        for (Projectile projectile : projectiles) projectile.update(delta);

        // removeIf deletes matching items safely (removing inside a for-each loop would throw
        // ConcurrentModificationException).
        projectiles.removeIf(Projectile::isDone);

        // An Iterator also allows removal while looping, and lets us do extra work per removed enemy.
        Iterator<Enemy> it = enemies.iterator();
        while (it.hasNext()) {
            Enemy enemy = it.next();
            if (enemy.hasEscaped()) {
                lives -= enemy.getType().livesCost();
                it.remove();
            } else if (enemy.isDead()) {
                it.remove(); // step 5: award gold here
            }
        }

        if (lives <= 0) {
            lives = 0;
            state = State.LOST;
        } else if (state == State.WAVE_RUNNING && spawner.isFinished() && enemies.isEmpty()) {
            spawner = null;
            state = wavesStarted >= waves.size() ? State.WON : State.BETWEEN_WAVES;
        }
        // The world stops updating once the game is over, so shots still in flight would hang frozen in
        // the air. Between waves they keep flying (and fizzle out) because update() keeps running.
        if (state == State.WON || state == State.LOST) projectiles.clear();
    }

    /** Living enemies, read-only. */
    public List<Enemy> getEnemies() {
        return enemiesView;
    }

    /** Towers, read-only. */
    public List<Tower> getTowers() {
        return towersView;
    }

    /** Projectiles in flight, read-only. */
    public List<Projectile> getProjectiles() {
        return projectilesView;
    }

    public int getLives() {
        return lives;
    }

    public State getState() {
        return state;
    }

    /** 1-based number of the current (or last finished) wave; 0 before the first wave. */
    public int getWaveNumber() {
        return wavesStarted;
    }

    public int getWaveCount() {
        return waves.size();
    }
}
