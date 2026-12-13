package io.github.pkalogerop.towerDefense.data;

/**
 * One entry of {@code data/levels.json}: what the level select screen shows. The level's content (map,
 * waves, gold) lives in its own file, loaded only when the level is played.
 *
 * @param id   stable key, used for saved progress: never rename it once players have saves
 * @param name display name
 * @param file the level's JSON file inside assets, e.g. "data/levels/level1.json"
 */
public record LevelInfo(String id, String name, String file) {
}
