package io.github.pkalogerop.towerDefense.data;

import io.github.pkalogerop.towerDefense.world.EnemyType;
import io.github.pkalogerop.towerDefense.world.TowerType;
import java.util.List;
import java.util.Optional;

/**
 * Every tower and enemy type, as loaded from {@code data/towers.json} and {@code data/enemies.json}.
 * Lists keep the file order: the shop shows towers in this order, and key 1 = the first tower.
 */
public record GameContent(List<TowerType> towers, List<EnemyType> enemies) {

    public GameContent {
        towers = List.copyOf(towers);
        enemies = List.copyOf(enemies);
    }

    public Optional<EnemyType> enemy(String id) {
        return enemies.stream().filter(e -> e.id().equals(id)).findFirst();
    }

    public Optional<TowerType> tower(String id) {
        return towers.stream().filter(t -> t.id().equals(id)).findFirst();
    }
}
