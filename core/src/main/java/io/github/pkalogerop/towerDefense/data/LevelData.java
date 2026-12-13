package io.github.pkalogerop.towerDefense.data;

import io.github.pkalogerop.towerDefense.world.Wave;
import java.util.List;

/**
 * One level, as loaded from {@code data/levels/<name>.json}.
 *
 * @param mapFile        Tiled map inside assets, e.g. "maps/level1.tmx"
 * @param startingGold   gold at the start
 * @param startingLives  lives at the start
 * @param waveClearBonus gold paid every time a wave is cleared
 * @param waves          in order
 */
public record LevelData(String mapFile, int startingGold, int startingLives, int waveClearBonus, List<Wave> waves) {

    public LevelData {
        waves = List.copyOf(waves);
    }
}
