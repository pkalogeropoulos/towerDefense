package io.github.pkalogerop.towerDefense.data;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.pkalogerop.towerDefense.world.EnemyType;
import io.github.pkalogerop.towerDefense.world.TowerType;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * Loads the REAL data files from assets/data (Gradle runs tests from the assets folder) and checks that
 * they are valid and that every file they mention exists. A typo in a data file then fails the build,
 * not the game. It checks validity only, never specific balance numbers, so balancing never breaks it.
 */
class ShippedDataTest {

    private static String read(String file) throws IOException {
        return Files.readString(Path.of(file), StandardCharsets.UTF_8);
    }

    private static GameContent shippedContent() throws IOException {
        return ContentLoader.parseContent(
                read(ContentLoader.TOWERS_FILE), ContentLoader.TOWERS_FILE,
                read(ContentLoader.ENEMIES_FILE), ContentLoader.ENEMIES_FILE);
    }

    @Test
    void towersAndEnemiesAreValidAndTheirSpritesExist() throws IOException {
        GameContent content = shippedContent();
        assertFalse(content.towers().isEmpty());
        assertFalse(content.enemies().isEmpty());

        List<String> sprites = new ArrayList<>();
        for (TowerType t : content.towers()) {
            sprites.addAll(t.sprites());
            assertTrue(Files.exists(Path.of(t.fireSound())), "missing sound file: " + t.fireSound());
        }
        for (EnemyType e : content.enemies()) sprites.addAll(e.sprites());
        for (String sprite : sprites) assertTrue(Files.exists(Path.of(sprite)), "missing sprite file: " + sprite);
    }

    @Test
    void everyLevelIsValidAndItsMapExists() throws IOException {
        GameContent content = shippedContent();
        List<Path> levels;
        try (Stream<Path> files = Files.list(Path.of("data/levels"))) {
            levels = files.filter(p -> p.toString().endsWith(".json")).sorted().toList();
        }
        assertFalse(levels.isEmpty(), "no level files in data/levels");

        for (Path file : levels) {
            LevelData level = ContentLoader.parseLevel(read(file.toString()), file.toString(), content);
            assertTrue(Files.exists(Path.of(level.mapFile())), file + ": missing map file " + level.mapFile());
        }
    }
}
