package io.github.pkalogerop.towerDefense.data;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.g2d.TextureAtlas.TextureAtlasData;
import io.github.pkalogerop.towerDefense.art.SpriteManifest;
import io.github.pkalogerop.towerDefense.art.Sprites;
import io.github.pkalogerop.towerDefense.world.EnemyType;
import io.github.pkalogerop.towerDefense.world.TowerType;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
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
     * Region names in the packed atlas, as "name" and, for numbered frames, "name#index" (the packer turns a
     * trailing "_2" in a file name into frame index 2). TextureAtlasData only PARSES the .atlas text file (no
     * GPU needed), and {@code new FileHandle(File)} works without a running libGDX application.
     */
    private static Set<String> atlasRegions() {
        FileHandle atlasFile = new FileHandle(Path.of("atlas/sprites.atlas").toFile());
        assertTrue(atlasFile.exists(), "atlas/sprites.atlas missing: run gradlew packTextures");
        TextureAtlasData data = new TextureAtlasData(atlasFile, atlasFile.parent(), false);
        Set<String> names = new java.util.HashSet<>();
        for (TextureAtlasData.Region region : data.getRegions()) {
            names.add(region.index < 0 ? region.name : region.name + "#" + region.index);
        }
        return names;
    }

    private static SpriteManifest manifest() {
        FileHandle file = new FileHandle(Path.of(SpriteManifest.FILE).toFile());
        assertTrue(file.exists(), SpriteManifest.FILE + " missing: run gradlew renderSprites");
        return SpriteManifest.load(file);
    }

    /**
     * Checks that the game can find sprite {@code name} the way {@link io.github.pkalogerop.towerDefense.art.Sprites}
     * looks it up: a 3D-rendered one (in the manifest) needs all its frames in the atlas under "r3d/", any other
     * name needs a plain atlas image.
     */
    private static void assertSpriteExists(String name, SpriteManifest manifest, Set<String> regions) {
        SpriteManifest.Entry e = manifest.get(name);
        if (e == null) {
            assertTrue(regions.contains(name), "sprite '" + name + "' is neither rendered (" + SpriteManifest.FILE
                    + ") nor in the atlas");
            return;
        }
        String region = SpriteManifest.ATLAS_PREFIX + name;
        if (e.frames() > 1) {
            for (int i = 0; i < e.frames(); i++) {
                assertTrue(regions.contains(region + "#" + i), "frame " + i + " of '" + region
                        + "' is not in the atlas: run gradlew renderSprites packTextures");
            }
            return;
        }
        int cut = region.lastIndexOf('_');
        boolean numbered = cut > 0 && region.substring(cut + 1).matches("\\d+");
        assertTrue(regions.contains(region) || numbered
                        && regions.contains(region.substring(0, cut) + "#" + Integer.parseInt(region.substring(cut + 1))),
                "'" + region + "' is not in the atlas: run gradlew renderSprites packTextures");
    }

    @Test
    void towersAndEnemiesAreValidAndTheirSpritesExist() throws IOException {
        GameContent content = shippedContent();
        assertFalse(content.towers().isEmpty());
        assertFalse(content.enemies().isEmpty());
        SpriteManifest manifest = manifest();
        Set<String> regions = atlasRegions();

        for (TowerType t : content.towers()) {
            for (int level = 1; level <= t.levels().size(); level++) {
                assertSpriteExists(Sprites.bodyName(manifest, t.baseSprite(), level), manifest, regions);
            }
            assertSpriteExists(t.headSprite(), manifest, regions);
            assertSpriteExists(t.projectileSprite(), manifest, regions);
            assertTrue(Files.exists(Path.of(t.fireSound())), "missing sound file: " + t.fireSound());
            assertFalse(t.description().isBlank(), "tower '" + t.id() + "' has no description (shown in the shop info box)");
        }
        for (EnemyType e : content.enemies()) {
            for (String sprite : e.allSprites()) assertSpriteExists(sprite, manifest, regions); // bodies + trail
        }
    }

    @Test
    void everyRenderedSpriteIsInTheAtlas() {
        SpriteManifest manifest = manifest();
        assertFalse(manifest.entries().isEmpty());
        Set<String> regions = atlasRegions();
        for (String name : manifest.entries().keySet()) assertSpriteExists(name, manifest, regions);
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

    /**
     * Every map uses the meadow tileset, its ground is plain ground or road from it, and every decoration names a
     * rendered sprite (the game draws decorations as 3D sprites). Plain XML, no GPU needed.
     */
    @Test
    void everyMapUsesTheMeadowTilesetAndItsDecorationsHaveSprites() throws Exception {
        Map<Integer, Map<String, String>> tiles = tileProperties("tiles/meadow.tsx");
        SpriteManifest manifest = manifest();
        GameContent content = shippedContent();
        for (LevelInfo info : ContentLoader.parseLevelList(read(ContentLoader.LEVELS_FILE), ContentLoader.LEVELS_FILE)) {
            String map = ContentLoader.parseLevel(read(info.file()), info.file(), content).mapFile();
            String xml = read(map);
            assertTrue(xml.contains("source=\"../tiles/meadow.tsx\""), map + " must use the meadow tileset (gradlew convertMaps)");
            for (int gid : layerGids(xml, "ground")) {
                String kind = tiles.getOrDefault(gid - 1, Map.of()).get("kind");
                assertTrue("plain".equals(kind) || "road".equals(kind), map + ": ground tile " + gid + " is not ground");
            }
            for (int gid : layerGids(xml, "decor")) {
                if (gid == 0) continue;
                String sprite = tiles.getOrDefault(gid - 1, Map.of()).get("sprite");
                assertTrue(sprite != null && manifest.has(sprite), map + ": decoration " + gid + " has no rendered sprite");
            }
        }
    }

    /** Every level card shows its map: each map needs its picture in the atlas (gradlew mapPreviews packTextures). */
    @Test
    void everyMapHasAPreviewInTheAtlas() throws Exception {
        GameContent content = shippedContent();
        Set<String> regions = atlasRegions();
        for (LevelInfo info : ContentLoader.parseLevelList(read(ContentLoader.LEVELS_FILE), ContentLoader.LEVELS_FILE)) {
            String map = ContentLoader.parseLevel(read(info.file()), info.file(), content).mapFile();
            String name = map.substring(map.lastIndexOf('/') + 1).replace(".tmx", "");
            assertTrue(regions.contains("previews/" + name), "no preview of " + map + ": run gradlew mapPreviews packTextures");
        }
    }

    /** Tile id to its Tiled properties, from a .tsx file. */
    private static Map<Integer, Map<String, String>> tileProperties(String tsx) throws Exception {
        var doc = javax.xml.parsers.DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(Path.of(tsx).toFile());
        Map<Integer, Map<String, String>> result = new java.util.HashMap<>();
        var tiles = doc.getElementsByTagName("tile");
        for (int i = 0; i < tiles.getLength(); i++) {
            var tile = (org.w3c.dom.Element) tiles.item(i);
            Map<String, String> props = new java.util.HashMap<>();
            var list = tile.getElementsByTagName("property");
            for (int j = 0; j < list.getLength(); j++) {
                var p = (org.w3c.dom.Element) list.item(j);
                props.put(p.getAttribute("name"), p.getAttribute("value"));
            }
            result.put(Integer.parseInt(tile.getAttribute("id")), props);
        }
        return result;
    }

    /** The gids of a CSV tile layer (empty if the map has no such layer). */
    private static List<Integer> layerGids(String xml, String layer) {
        var m = java.util.regex.Pattern.compile("<layer[^>]*name=\"" + layer + "\"[^>]*>\\s*<data encoding=\"csv\">(.*?)</data>",
                java.util.regex.Pattern.DOTALL).matcher(xml);
        if (!m.find()) return List.of();
        return java.util.Arrays.stream(m.group(1).split(",")).map(String::trim).filter(x -> !x.isEmpty())
                .map(Integer::parseInt).toList();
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
