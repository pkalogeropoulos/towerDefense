package io.github.pkalogerop.towerDefense.world;

import com.badlogic.gdx.math.Vector2;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;

/**
 * The state of one game: enemies, lives, waves, and the rules connecting them.
 *
 * <p>This is the "model". It knows nothing about screens, textures or input. The GameScreen ("view")
 * calls {@link #update(float)} every frame and draws what it finds here. Because of that separation,
 * the rules can be unit-tested without opening a window.
 */
public class GameWorld {

    public enum State { BETWEEN_WAVES, WAVE_RUNNING, WON, LOST }

    private final List<Vector2> path;
    private final List<Wave> waves;
    private final List<Enemy> enemies = new ArrayList<>();
    private final List<Enemy> enemiesView = Collections.unmodifiableList(enemies);

    private int lives;
    /** Number of waves started so far (1-based number of the current/last wave). */
    private int wavesStarted;
    private WaveSpawner spawner;
    private State state = State.BETWEEN_WAVES;

    public GameWorld(List<Vector2> path, List<Wave> waves, int startingLives) {
        if (waves.isEmpty()) throw new IllegalArgumentException("a level needs at least one wave");
        this.path = path;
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

    public void update(float delta) {
        if (state == State.WON || state == State.LOST) return;

        if (spawner != null) spawner.update(delta, type -> enemies.add(new Enemy(type, path)));

        // An Iterator lets us remove from the list while looping over it (a for-each loop would throw
        // ConcurrentModificationException).
        Iterator<Enemy> it = enemies.iterator();
        while (it.hasNext()) {
            Enemy enemy = it.next();
            enemy.update(delta);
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
    }

    /** Living enemies, read-only. */
    public List<Enemy> getEnemies() {
        return enemiesView;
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
