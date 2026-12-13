package io.github.pkalogerop.towerDefense.data;

import io.github.pkalogerop.towerDefense.world.EnemyType;
import io.github.pkalogerop.towerDefense.world.TowerType;
import java.util.List;
import java.util.Optional;

/**
 * Every tower and enemy type and the list of levels, as loaded from {@code data/towers.json},
 * {@code data/enemies.json} and {@code data/levels.json}.
 * Lists keep the file order: the shop shows towers in this order (key 1 = the first tower), and levels are
 * unlocked in this order.
 */
public record GameContent(List<TowerType> towers, List<EnemyType> enemies, List<LevelInfo> levels) {

    public GameContent {
        towers = List.copyOf(towers);
        enemies = List.copyOf(enemies);
        levels = List.copyOf(levels);
    }

    /** Position of the level in the list, or -1. */
    public int levelIndex(String id) {
        for (int i = 0; i < levels.size(); i++) if (levels.get(i).id().equals(id)) return i;
        return -1;
    }

    public Optional<EnemyType> enemy(String id) {
        return enemies.stream().filter(e -> e.id().equals(id)).findFirst();
    }

    public Optional<TowerType> tower(String id) {
        return towers.stream().filter(t -> t.id().equals(id)).findFirst();
    }
}
