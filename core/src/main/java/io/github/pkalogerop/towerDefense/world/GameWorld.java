package io.github.pkalogerop.towerDefense.world;

import com.badlogic.gdx.math.Vector2;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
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


    /** The map's routes by name, in map order; the first one is the default for groups that name none. */
    private final Map<String, Path> paths;
    private final Path defaultPath;
    private final BuildArea buildArea;
    private final List<Wave> waves;
    private final List<Enemy> enemies = new ArrayList<>();
    private final List<Enemy> enemiesView = Collections.unmodifiableList(enemies);
    private final List<Tower> towers = new ArrayList<>();
    private final List<Tower> towersView = Collections.unmodifiableList(towers);
    private final List<Projectile> projectiles = new ArrayList<>();
    private final List<Projectile> projectilesView = Collections.unmodifiableList(projectiles);

    private final int waveClearBonus;
    private int lives;
    private int gold;
    /** Number of waves started so far (1-based number of the current/last wave). */
    private int wavesStarted;
    private WaveSpawner spawner;
    private State state = State.BETWEEN_WAVES;

    private GameEvents events = GameEvents.NONE;
    /** The tower currently being updated; lets {@link #onShot} name the shooter without a new lambda per tower. */
    private Tower firingTower;
    /** Created once and reused every frame (a capturing lambda per tower per frame would be garbage). */
    private final java.util.function.Consumer<Projectile> onShot = this::onShot;
    private final java.util.function.Consumer<Enemy> onPushed = this::onPushed;
    private final java.util.function.Consumer<Wave.SpawnGroup> onSpawn = this::spawn;

    /** A world with a single enemy route (most tests). */
    public GameWorld(List<Vector2> path, BuildArea buildArea, List<Wave> waves,
                     int startingLives, int startingGold, int waveClearBonus) {
        this(Map.of("default", path), buildArea, waves, startingLives, startingGold, waveClearBonus);
    }

    /**
     * @param paths          enemy routes by name, in world units; iteration order matters (first = default)
     * @param buildArea      which tiles accept towers
     * @param waves          in order
     * @param startingLives  lives at the start
     * @param startingGold   gold at the start
     * @param waveClearBonus gold paid every time a wave is fully cleared
     */
    public GameWorld(Map<String, List<Vector2>> paths, BuildArea buildArea, List<Wave> waves,
                     int startingLives, int startingGold, int waveClearBonus) {
        if (waves.isEmpty()) throw new IllegalArgumentException("a level needs at least one wave");
        if (paths.isEmpty()) throw new IllegalArgumentException("a level needs at least one path");
        this.paths = new LinkedHashMap<>();
        paths.forEach((name, points) -> this.paths.put(name, new Path(points)));
        this.defaultPath = this.paths.values().iterator().next();
        // Every group must name an existing path: fail now, with a clear message, rather than mid-wave.
        for (int w = 0; w < waves.size(); w++) {
            for (Wave.SpawnGroup group : waves.get(w).groups()) {
                if (group.path() != null && !this.paths.containsKey(group.path())) {
                    throw new IllegalArgumentException("wave " + (w + 1) + ": unknown path '" + group.path()
                            + "' (the map has: " + String.join(", ", this.paths.keySet()) + ")");
                }
            }
        }
        this.buildArea = buildArea;
        this.waves = List.copyOf(waves);
        this.lives = startingLives;
        this.gold = startingGold;
        this.waveClearBonus = waveClearBonus;
    }

    /** Sets who gets told about game events (sounds/effects in the screen, recorders in tests). */
    public void setEvents(GameEvents events) {
        this.events = events == null ? GameEvents.NONE : events;
    }

    /** Starts the next wave. Only allowed between waves; returns false (and does nothing) otherwise. */
    public boolean startNextWave() {
        if (state != State.BETWEEN_WAVES) return false;
        spawner = new WaveSpawner(waves.get(wavesStarted));
        wavesStarted++;
        state = State.WAVE_RUNNING;
        events.waveStarted(wavesStarted);
        return true;
    }

    /** True if the tile accepts towers and has none yet. */
    public boolean canBuild(int col, int row) {
        return buildArea.isBuildable(col, row) && towerAt(col, row) == null;
    }

    public boolean canAfford(int cost) {
        return gold >= cost;
    }

    /**
     * Builds a tower if the tile allows it, the player can pay, and the game is not over.
     * Returns whether it was built. All gold changes happen in this class, so no UI bug can create a free tower.
     */
    public boolean buildTower(TowerType type, int col, int row) {
        if (isOver() || !canBuild(col, row) || !canAfford(type.buildCost())) return false;
        gold -= type.buildCost();
        Tower tower = new Tower(type, col, row);
        towers.add(tower);
        events.towerBuilt(tower);
        return true;
    }

    /** Upgrades the tower one level if it is not maxed and the player can pay. Returns whether it worked. */
    public boolean upgradeTower(Tower tower) {
        if (isOver() || !towers.contains(tower) || tower.isMaxLevel() || !canAfford(tower.upgradeCost())) return false;
        gold -= tower.upgradeCost();
        tower.upgrade();
        events.towerUpgraded(tower);
        return true;
    }

    /** Removes the tower and refunds {@link Tower#sellValue()}. Returns whether it worked. */
    public boolean sellTower(Tower tower) {
        if (isOver() || !towers.remove(tower)) return false;
        gold += tower.sellValue();
        events.towerSold(tower, tower.sellValue());
        return true;
    }

    private boolean isOver() {
        return state == State.WON || state == State.LOST;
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
        if (isOver()) return;

        if (spawner != null) spawner.update(delta, onSpawn);

        for (Enemy enemy : enemies) enemy.update(delta);
        for (Tower tower : towers) {
            firingTower = tower;
            tower.update(delta, enemiesView, onShot);
        }
        firingTower = null;
        for (Projectile projectile : projectiles) {
            projectile.update(delta, enemiesView, onPushed);
            if (projectile.hasHit()) events.projectileHit(projectile);
        }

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
                events.enemyEscaped(enemy);
            } else if (enemy.isDead()) {
                gold += enemy.getType().reward();
                it.remove();
                events.enemyKilled(enemy);
            }
        }

        if (lives <= 0) {
            lives = 0;
            state = State.LOST;
            events.gameLost();
        } else if (state == State.WAVE_RUNNING && spawner.isFinished() && enemies.isEmpty()) {
            spawner = null;
            gold += waveClearBonus;
            events.waveCleared(wavesStarted, waveClearBonus);
            state = wavesStarted >= waves.size() ? State.WON : State.BETWEEN_WAVES;
            if (state == State.WON) events.gameWon();
        }
        // The world stops updating once the game is over, so shots still in flight would hang frozen in
        // the air. Between waves they keep flying (and fizzle out) because update() keeps running.
        if (isOver()) projectiles.clear();
    }

    private void spawn(Wave.SpawnGroup group) {
        enemies.add(new Enemy(group.type(), group.path() == null ? defaultPath : paths.get(group.path())));
    }

    private void onPushed(Enemy enemy) {
        events.enemyPushedBack(enemy);
    }

    private void onShot(Projectile projectile) {
        projectiles.add(projectile);
        events.shotFired(firingTower, projectile);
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

    public int getGold() {
        return gold;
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
