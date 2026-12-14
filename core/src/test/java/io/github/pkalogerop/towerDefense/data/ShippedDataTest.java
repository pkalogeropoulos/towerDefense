package io.github.pkalogerop.towerDefense.data;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.g2d.TextureAtlas.TextureAtlasData;
import io.github.pkalogerop.towerDefense.world.EnemyType;
import io.github.pkalogerop.towerDefense.world.TowerType;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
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

    /**
     * Region names in the packed atlas. TextureAtlasData only PARSES the .atlas text file (no GPU needed), and
     * {@code new FileHandle(File)} works without a running libGDX application.
     */
    private static Set<String> atlasRegions() {
        FileHandle atlasFile = new FileHandle(Path.of("atlas/sprites.atlas").toFile());
        assertTrue(atlasFile.exists(), "atlas/sprites.atlas missing: run gradlew packTextures");
        TextureAtlasData data = new TextureAtlasData(atlasFile, atlasFile.parent(), false);
        Set<String> names = new java.util.HashSet<>();
        for (TextureAtlasData.Region region : data.getRegions()) names.add(region.name);
        return names;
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
            assertFalse(t.description().isBlank(), "tower '" + t.id() + "' has no description (shown in the shop info box)");
        }
        for (EnemyType e : content.enemies()) sprites.addAll(e.allSprites()); // body sprites + trail
        Set<String> regions = atlasRegions();
        for (String sprite : sprites) {
            assertTrue(regions.contains(sprite), "sprite '" + sprite + "' is not in the atlas (atlas has: "
                    + regions.stream().sorted().collect(Collectors.joining(", ")) + ")");
        }
    }

    @Test
    void everyListedLevelIsValidAndItsMapExists() throws IOException {
        GameContent content = shippedContent();
        List<LevelInfo> levels = ContentLoader.parseLevelList(read(ContentLoader.LEVELS_FILE), ContentLoader.LEVELS_FILE);

        for (LevelInfo info : levels) {
            assertTrue(Files.exists(Path.of(info.file())), "levels.json: level '" + info.id() + "': missing file " + info.file());
            LevelData level = ContentLoader.parseLevel(read(info.file()), info.file(), content);
            assertTrue(Files.exists(Path.of(level.mapFile())), info.file() + ": missing map file " + level.mapFile());
        }
    }

    /**
     * Every "path" a wave group names must be a polyline in the level's map. The game checks this when the
     * level starts; here we catch a typo ("nroth") at build time. The .tmx is plain XML, so no GPU is needed.
     */
    @Test
    void everyPathNamedByAWaveExistsInItsMap() throws Exception {
        GameContent content = shippedContent();
        for (LevelInfo info : ContentLoader.parseLevelList(read(ContentLoader.LEVELS_FILE), ContentLoader.LEVELS_FILE)) {
            LevelData level = ContentLoader.parseLevel(read(info.file()), info.file(), content);
            Set<String> mapPaths = polylineNames(level.mapFile());
            assertFalse(mapPaths.isEmpty(), level.mapFile() + ": no named polyline in the 'path' layer");
            for (int w = 0; w < level.waves().size(); w++) {
                for (var group : level.waves().get(w).groups()) {
                    if (group.path() == null) continue;
                    assertTrue(mapPaths.contains(group.path()), info.file() + ": wave " + (w + 1) + " uses path '"
                            + group.path() + "', but " + level.mapFile() + " only has " + mapPaths);
                }
            }
        }
    }

    /** Names of the polyline objects in the map's object layer named "path". */
    private static Set<String> polylineNames(String mapFile) throws Exception {
        var doc = javax.xml.parsers.DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(Path.of(mapFile).toFile());
        Set<String> names = new java.util.TreeSet<>();
        var groups = doc.getElementsByTagName("objectgroup");
        for (int g = 0; g < groups.getLength(); g++) {
            var group = (org.w3c.dom.Element) groups.item(g);
            if (!"path".equals(group.getAttribute("name"))) continue;
            var objects = group.getElementsByTagName("object");
            for (int o = 0; o < objects.getLength(); o++) {
                var object = (org.w3c.dom.Element) objects.item(o);
                if (object.getElementsByTagName("polyline").getLength() > 0) names.add(object.getAttribute("name"));
            }
        }
        return names;
    }

    /** A level file that isn't in levels.json can never be played: almost certainly a mistake. */
    @Test
    void everyLevelFileIsListed() throws IOException {
        Set<String> listed = ContentLoader.parseLevelList(read(ContentLoader.LEVELS_FILE), ContentLoader.LEVELS_FILE)
                .stream().map(LevelInfo::file).collect(Collectors.toSet());
        try (Stream<Path> files = Files.list(Path.of("data/levels"))) {
            for (Path file : files.filter(p -> p.toString().endsWith(".json")).toList()) {
                String asset = "data/levels/" + file.getFileName();
                assertTrue(listed.contains(asset), asset + " is not listed in " + ContentLoader.LEVELS_FILE);
            }
        }
    }
}
