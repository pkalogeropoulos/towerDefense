package io.github.pkalogerop.towerDefense.world;

import java.util.function.Consumer;

/** Releases the enemies of one {@link Wave} over time. */
public class WaveSpawner {

    private final Wave wave;
    private int groupIndex;
    private int spawnedInGroup;
    /** Seconds until the next enemy is due. */
    private float timer;

    public WaveSpawner(Wave wave) {
        this.wave = wave;
        this.timer = wave.groups().get(0).delayBefore();
    }

    /**
     * Advances time by {@code delta} and hands the group of every enemy that became due to {@code spawn}
     * (the group says what to spawn and on which path).
     *
     * <p>The timer is increased with {@code +=} instead of being reset to the interval, so any time left
     * over is kept (same idea as the leftover distance in {@link Enemy#update(float)}). A long frame can
     * therefore spawn several enemies, and the average spacing stays exact.
     */
    public void update(float delta, Consumer<Wave.SpawnGroup> spawn) {
        if (isFinished()) return;
        timer -= delta;
        while (!isFinished() && timer <= 0) {
            Wave.SpawnGroup group = wave.groups().get(groupIndex);
            spawn.accept(group);
            spawnedInGroup++;
            if (spawnedInGroup < group.count()) {
                timer += group.interval();
            } else {
                groupIndex++;
                spawnedInGroup = 0;
                if (!isFinished()) timer += wave.groups().get(groupIndex).delayBefore();
            }
        }
    }

    /** True once every enemy of the wave has been spawned (they may still be walking). */
    public boolean isFinished() {
        return groupIndex >= wave.groups().size();
    }
}
