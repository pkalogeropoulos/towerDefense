package io.github.pkalogerop.towerDefense.data;

import static io.github.pkalogerop.towerDefense.TowerDefenseGame.TILE_SIZE;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import com.badlogic.gdx.utils.JsonWriter;
import com.badlogic.gdx.utils.SerializationException;
import io.github.pkalogerop.towerDefense.world.EnemyType;
import io.github.pkalogerop.towerDefense.world.TowerType;
import io.github.pkalogerop.towerDefense.world.Wave;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Reads the JSON data files into our records, validating everything on the way in.
 *
 * <p><b>Validate at the boundary:</b> data from outside the program (files, network, users) is checked once,
 * here, with messages that say exactly where the problem is, e.g.
 * {@code towers.json: tower 'gun', level 2: 'damage' must be >= 0 (was -3)}. After that, the game logic can
 * trust its records. A typo in a data file must never become a NullPointerException in the middle of a game.
 *
 * <p>The JSON is mapped by hand (libGDX's {@link JsonReader} gives us a tree of {@link JsonValue}s) rather
 * than with an automatic mapper, because automatic mappers need no-argument constructors and mutable
 * fields, which Java records don't have, and because hand mapping lets every rule give a precise message.
 *
 * <p>Units: distances and speeds are written in TILES in the files (what a designer thinks in) and converted
 * to world units here. The {@code parse...} methods take JSON text, so tests don't need files.
 */
public final class ContentLoader {

    public static final String TOWERS_FILE = "data/towers.json";
    public static final String ENEMIES_FILE = "data/enemies.json";
    public static final String LEVELS_FILE = "data/levels.json";

    private ContentLoader() {
    }

    // ------------------------------------------------------------------- entry points for the game

    /** Loads {@link #TOWERS_FILE}, {@link #ENEMIES_FILE} and {@link #LEVELS_FILE} from the assets folder. */
    public static GameContent loadContent() {
        return new GameContent(
                parseTowers(read(TOWERS_FILE), TOWERS_FILE),
                parseEnemies(read(ENEMIES_FILE), ENEMIES_FILE),
                parseLevelList(read(LEVELS_FILE), LEVELS_FILE));
    }

    /** Loads a level file from the assets folder, e.g. {@code "data/levels/level1.json"}. */
    public static LevelData loadLevel(String file, GameContent content) {
        return parseLevel(read(file), file, content);
    }

    private static String read(String file) {
        if (!Gdx.files.internal(file).exists()) throw new DataException(file + ": file not found");
        return Gdx.files.internal(file).readString("UTF-8");
    }

    // ------------------------------------------------------------------------------------- parsing

    /** Towers and enemies only, with an empty level list (for tests that don't need levels). */
    public static GameContent parseContent(String towersJson, String towersName, String enemiesJson, String enemiesName) {
        return new GameContent(parseTowers(towersJson, towersName), parseEnemies(enemiesJson, enemiesName), List.of());
    }

    /** The ordered level list: ids must be unique, since saved progress is keyed by id. */
    public static List<LevelInfo> parseLevelList(String json, String fileName) {
        Node root = parseRoot(json, fileName);
        List<LevelInfo> levels = new ArrayList<>();
        Set<String> ids = new HashSet<>();
        for (Node l : root.array("levels", "level")) {
            String id = l.string("id");
            l = l.renamed(fileName + ": level '" + id + "'");
            if (!ids.add(id)) throw l.error("duplicate id '" + id + "'");
            levels.add(new LevelInfo(id, l.string("name"), l.string("file")));
        }
        if (levels.isEmpty()) throw root.error("'levels' must contain at least one level");
        return levels;
    }

    static List<TowerType> parseTowers(String json, String fileName) {
        Node root = parseRoot(json, fileName);
        List<TowerType> towers = new ArrayList<>();
        Set<String> ids = new HashSet<>();
        for (Node t : root.array("towers", "tower")) {
            String id = t.string("id");
            t = t.renamed(fileName + ": tower '" + id + "'"); // from here on, errors name the tower
            if (!ids.add(id)) throw t.error("duplicate id '" + id + "'");

            Node sprites = t.object("sprites");
            List<TowerType.Level> levels = new ArrayList<>();
            int number = 1;
            for (Node l : t.array("levels", "level")) {
                Node level = l.renamed(t.where + ", level " + number++);
                float slowFactor = 1f, slowSeconds = 0f;
                if (level.has("slow")) {
                    Node slow = level.object("slow");
                    slowFactor = slow.numberBetween("factor", 0f, 1f);
                    slowSeconds = slow.positive("seconds");
                }
                // "chain": { "count": 3, "jump": 1.5 }: chain lightning, count = enemies hit in total.
                int chainCount = 1;
                float chainJump = 0f;
                if (level.has("chain")) {
                    if (level.has("splashRadius")) throw level.error("can't have both 'splashRadius' and 'chain'");
                    Node chain = level.object("chain");
                    chainCount = chain.integerAtLeast("count", 2);
                    chainJump = chain.positive("jump") * TILE_SIZE;
                }
                levels.add(new TowerType.Level(
                        level.integerAtLeast("cost", 0),
                        level.positive("range") * TILE_SIZE,
                        level.positive("fireRate"),
                        level.numberAtLeast("damage", 0),
                        level.optionalNumberAtLeast("splashRadius", 0, 0) * TILE_SIZE,
                        slowFactor, slowSeconds,
                        level.optionalNumberAtLeast("knockback", 0, 0) * TILE_SIZE,
                        chainCount, chainJump,
                        level.optionalNumberAtLeast("snare", 0, 0)));
            }
            if (levels.isEmpty()) throw t.error("'levels' must contain at least one level");

            // "targets": ["ground"], ["air"] or both; optional, default ground only.
            boolean ground = true, air = false;
            if (t.has("targets")) {
                ground = false;
                for (Node target : t.array("targets", "target")) {
                    switch (target.asString()) {
                        case "ground" -> ground = true;
                        case "air" -> air = true;
                        default -> throw target.error("must be \"ground\" or \"air\" (was \"" + target.asString() + "\")");
                    }
                }
                if (!ground && !air) throw t.error("'targets' must contain \"ground\" and/or \"air\"");
            }
            towers.add(new TowerType(id, t.string("name"),
                    t.positive("projectileSpeed") * TILE_SIZE,
                    t.positive("turnSpeed"),
                    levels,
                    sprites.string("base"), sprites.string("head"), sprites.string("projectile"),
                    t.string("fireSound"),
                    ground, air,
                    t.optionalNumberAtLeast("headPivotY", 0, TowerType.DEFAULT_HEAD_PIVOT_Y),
                    t.optionalNumberAtLeast("barrelLength", 0, TowerType.DEFAULT_BARREL_LENGTH),
                    t.has("description") ? t.string("description") : ""));
        }
        if (towers.isEmpty()) throw root.error("'towers' must contain at least one tower");
        return towers;
    }

    static List<EnemyType> parseEnemies(String json, String fileName) {
        Node root = parseRoot(json, fileName);
        List<EnemyType> enemies = new ArrayList<>();
        Set<String> ids = new HashSet<>();
        for (Node e : root.array("enemies", "enemy")) {
            String id = e.string("id");
            e = e.renamed(fileName + ": enemy '" + id + "'");
            if (!ids.add(id)) throw e.error("duplicate id '" + id + "'");

            List<String> sprites = new ArrayList<>();
            for (Node s : e.array("sprites", "sprite")) sprites.add(s.asString());
            if (sprites.isEmpty()) throw e.error("'sprites' must contain at least one image");

            enemies.add(new EnemyType(id,
                    e.integerAtLeast("maxHp", 1),
                    e.positive("speed") * TILE_SIZE,
                    e.integerAtLeast("livesCost", 0),
                    e.integerAtLeast("reward", 0),
                    sprites,
                    e.optionalIntegerAtLeast("armor", 0, 0),
                    e.optionalBoolean("flying", false),
                    e.optionalBoolean("knockbackImmune", false),
                    e.optionalBoolean("snareImmune", false),
                    e.has("trail") ? e.string("trail") : null));
        }
        if (enemies.isEmpty()) throw root.error("'enemies' must contain at least one enemy");
        return enemies;
    }

    public static LevelData parseLevel(String json, String fileName, GameContent content) {
        Node root = parseRoot(json, fileName);
        // Optional: tougher enemies on later levels. Each enemy type is scaled once per level, so all its groups
        // share the same scaled type.
        float hpMultiplier = root.optionalNumberAtLeast("hpMultiplier", 0.1f, 1);
        Map<String, EnemyType> scaled = new HashMap<>();
        List<Wave> waves = new ArrayList<>();
        int waveNumber = 1;
        for (Node w : root.array("waves", "wave")) {
            Node wave = w.renamed(fileName + ": wave " + waveNumber++);
            List<Wave.SpawnGroup> groups = new ArrayList<>();
            int groupNumber = 1;
            for (Node g : wave.array("groups", "group")) {
                Node group = g.renamed(wave.where + ", group " + groupNumber++);
                String enemyId = group.string("enemy");
                EnemyType type = content.enemy(enemyId).orElseThrow(() -> group.error("unknown enemy '" + enemyId
                        + "' (known: " + content.enemies().stream().map(EnemyType::id).collect(Collectors.joining(", ")) + ")"));
                groups.add(new Wave.SpawnGroup(scaled.computeIfAbsent(enemyId, id -> type.withHpMultiplier(hpMultiplier)),
                        group.integerAtLeast("count", 1),
                        group.numberAtLeast("interval", 0),
                        group.optionalNumberAtLeast("delay", 0, 0),
                        group.has("path") ? group.string("path") : null)); // checked against the map when the level starts
            }
            if (groups.isEmpty()) throw wave.error("'groups' must contain at least one group");
            waves.add(new Wave(groups));
        }
        if (waves.isEmpty()) throw root.error("'waves' must contain at least one wave");

        return new LevelData(root.string("map"),
                root.integerAtLeast("startingGold", 0),
                root.integerAtLeast("startingLives", 1),
                root.integerAtLeast("waveClearBonus", 0),
                waves,
                hpMultiplier);
    }

    private static Node parseRoot(String json, String fileName) {
        JsonValue value;
        try {
            value = new JsonReader().parse(json);
        } catch (SerializationException e) {
            throw new DataException(fileName + ": invalid JSON: " + e.getMessage(), e);
        }
        if (value == null || !value.isObject()) throw new DataException(fileName + ": must be a JSON object { ... }");
        return new Node(value, fileName);
    }

    // ------------------------------------------------------------------------------ helper: Node

    /**
     * A JSON value plus a human-readable location ("towers.json: tower 'gun', level 2"), so that every
     * check can produce an error message pointing at the exact spot.
     */
    private record Node(JsonValue value, String where) {

        Node renamed(String newWhere) {
            return new Node(value, newWhere);
        }

        DataException error(String problem) {
            return new DataException(where + ": " + problem);
        }

        private JsonValue required(String key) {
            JsonValue v = value.get(key);
            if (v == null || v.isNull()) throw error("missing '" + key + "'");
            return v;
        }

        String string(String key) {
            JsonValue v = required(key);
            if (!v.isString() || v.asString().isBlank()) throw error("'" + key + "' must be non-empty text");
            return v.asString();
        }

        String asString() {
            if (!value.isString() || value.asString().isBlank()) throw error("expected non-empty text, was " + show(value));
            return value.asString();
        }

        float number(String key) {
            JsonValue v = required(key);
            if (!v.isNumber()) throw error("'" + key + "' must be a number (was " + show(v) + ")");
            return v.asFloat();
        }

        float positive(String key) {
            float n = number(key);
            if (n <= 0) throw error("'" + key + "' must be > 0 (was " + format(n) + ")");
            return n;
        }

        float numberAtLeast(String key, float min) {
            float n = number(key);
            if (n < min) throw error("'" + key + "' must be >= " + format(min) + " (was " + format(n) + ")");
            return n;
        }

        float optionalNumberAtLeast(String key, float min, float defaultValue) {
            return value.has(key) ? numberAtLeast(key, min) : defaultValue;
        }

        /** A number strictly above {@code min} and at most {@code max}, e.g. a slow factor in (0, 1]. */
        float numberBetween(String key, float min, float max) {
            float n = number(key);
            if (n <= min || n > max) throw error("'" + key + "' must be > " + format(min) + " and <= " + format(max) + " (was " + format(n) + ")");
            return n;
        }

        int optionalIntegerAtLeast(String key, int min, int defaultValue) {
            return value.has(key) ? integerAtLeast(key, min) : defaultValue;
        }

        boolean optionalBoolean(String key, boolean defaultValue) {
            if (!value.has(key)) return defaultValue;
            JsonValue v = value.get(key);
            if (!v.isBoolean()) throw error("'" + key + "' must be true or false (was " + show(v) + ")");
            return v.asBoolean();
        }

        boolean has(String key) {
            return value.has(key);
        }

        int integerAtLeast(String key, int min) {
            JsonValue v = required(key);
            if (!v.isLong()) throw error("'" + key + "' must be a whole number (was " + show(v) + ")");
            long n = v.asLong();
            if (n < min) throw error("'" + key + "' must be >= " + min + " (was " + n + ")");
            if (n > Integer.MAX_VALUE) throw error("'" + key + "' is too large (was " + n + ")");
            return (int) n;
        }

        Node object(String key) {
            JsonValue v = required(key);
            if (!v.isObject()) throw error("'" + key + "' must be an object { ... }");
            return new Node(v, where + ", " + key);
        }

        /** The elements of an array; each one's location is "<where>, <label> #n" until renamed. */
        List<Node> array(String key, String label) {
            JsonValue v = required(key);
            if (!v.isArray()) throw error("'" + key + "' must be a list [ ... ]");
            List<Node> nodes = new ArrayList<>();
            int i = 1;
            for (JsonValue child = v.child; child != null; child = child.next) {
                nodes.add(new Node(child, where + ", " + label + " #" + i++));
            }
            return nodes;
        }

        /** A value as it would appear in the file. Strings keep their quotes: (was "2") is text, (was 2) a number. */
        private static String show(JsonValue v) {
            return v.isString() ? "\"" + v.asString() + "\"" : v.toJson(JsonWriter.OutputType.json);
        }

        private static String format(float f) {
            return f == (long) f ? String.valueOf((long) f) : String.valueOf(f);
        }
    }
}
