package io.github.pkalogerop.towerDefense.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import io.github.pkalogerop.towerDefense.TowerDefenseGame;
import io.github.pkalogerop.towerDefense.world.EnemyType;
import io.github.pkalogerop.towerDefense.world.TowerType;
import io.github.pkalogerop.towerDefense.world.Wave;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * The loader turns JSON text into records, converts tiles to world units, and rejects bad data with a
 * message that points at the exact spot. Text blocks ({@code """ ... """}, Java 15+) keep the JSON readable.
 */
class ContentLoaderTest {

    private static final float TILE = TowerDefenseGame.TILE_SIZE;

    private static final String TOWERS = """
            { "towers": [ {
                "id": "gun", "name": "Gun", "projectileSpeed": 8, "turnSpeed": 540, "fireSound": "f.ogg",
                "sprites": { "base": "b.png", "head": "h.png", "projectile": "p.png" },
                "levels": [
                  { "cost": 50, "range": 2.5, "fireRate": 3, "damage": 2 },
                  { "cost": 40, "range": 3,   "fireRate": 4, "damage": 3 }
                ]
            } ] }
            """;

    private static final String ENEMIES = """
            { "enemies": [
                { "id": "soldier", "maxHp": 10, "speed": 1.5, "livesCost": 1, "reward": 5, "sprites": ["s.png"] },
                { "id": "tank", "maxHp": 40, "speed": 0.8, "livesCost": 3, "reward": 25, "sprites": ["t1.png", "t2.png"] }
            ] }
            """;

    private static final String LEVEL = """
            { "map": "maps/m.tmx", "startingGold": 150, "startingLives": 20, "waveClearBonus": 30,
              "waves": [
                { "groups": [ { "enemy": "soldier", "count": 6, "interval": 0.8 } ] },
                { "groups": [ { "enemy": "soldier", "count": 2, "interval": 1 },
                              { "enemy": "tank", "count": 1, "interval": 0, "delay": 2 } ] }
              ] }
            """;

    private static GameContent content() {
        return ContentLoader.parseContent(TOWERS, "towers.json", ENEMIES, "enemies.json");
    }

    // ------------------------------------------------------------------------------- valid data

    @Test
    void loadsTowersAndConvertsTilesToWorldUnits() {
        TowerType gun = content().towers().get(0);
        assertEquals("gun", gun.id());
        assertEquals("Gun", gun.name());
        assertEquals(8 * TILE, gun.projectileSpeed(), 0.001f);
        assertEquals(540f, gun.turnSpeed(), 0.001f, "degrees per second: no conversion");
        assertEquals("h.png", gun.headSprite());
        assertEquals("f.ogg", gun.fireSound());
        assertEquals(2, gun.levels().size());
        assertEquals(new TowerType.Level(50, 2.5f * TILE, 3f, 2f), gun.levels().get(0));
        assertEquals(40, gun.levels().get(1).cost());
    }

    @Test
    void loadsEnemiesInFileOrder() {
        List<EnemyType> enemies = content().enemies();
        assertEquals(List.of("soldier", "tank"), enemies.stream().map(EnemyType::id).toList());
        EnemyType tank = enemies.get(1);
        assertEquals(40, tank.maxHp());
        assertEquals(0.8f * TILE, tank.speed(), 0.001f);
        assertEquals(3, tank.livesCost());
        assertEquals(25, tank.reward());
        assertEquals(List.of("t1.png", "t2.png"), tank.sprites());
    }

    @Test
    void loadsALevelAndResolvesEnemyIds() {
        GameContent content = content();
        LevelData level = ContentLoader.parseLevel(LEVEL, "level.json", content);
        assertEquals("maps/m.tmx", level.mapFile());
        assertEquals(150, level.startingGold());
        assertEquals(20, level.startingLives());
        assertEquals(30, level.waveClearBonus());
        assertEquals(2, level.waves().size());

        Wave.SpawnGroup first = level.waves().get(0).groups().get(0);
        assertEquals(content.enemy("soldier").orElseThrow(), first.type());
        assertEquals(6, first.count());
        assertEquals(0f, first.delayBefore(), 0.001f, "'delay' is optional, default 0");

        Wave.SpawnGroup tanks = level.waves().get(1).groups().get(1);
        assertEquals("tank", tanks.type().id());
        assertEquals(2f, tanks.delayBefore(), 0.001f);
    }

    // ------------------------------------------------------------------------------- bad data

    private static String towersError(String towersJson) {
        return assertThrows(DataException.class,
                () -> ContentLoader.parseContent(towersJson, "towers.json", ENEMIES, "enemies.json")).getMessage();
    }

    private static String levelError(String levelJson) {
        return assertThrows(DataException.class,
                () -> ContentLoader.parseLevel(levelJson, "level.json", content())).getMessage();
    }

    @Test
    void negativeDamageNamesTowerAndLevel() {
        String json = TOWERS.replace("\"damage\": 3", "\"damage\": -3");
        assertEquals("towers.json: tower 'gun', level 2: 'damage' must be >= 0 (was -3)", towersError(json));
    }

    @Test
    void missingFieldIsReported() {
        String json = TOWERS.replace("\"turnSpeed\": 540,", "");
        assertEquals("towers.json: tower 'gun': missing 'turnSpeed'", towersError(json));
    }

    @Test
    void textWhereANumberBelongsIsReported() {
        String json = TOWERS.replace("\"range\": 2.5", "\"range\": \"far\"");
        assertEquals("towers.json: tower 'gun', level 1: 'range' must be a number (was \"far\")", towersError(json));
    }

    @Test
    void fractionWhereAWholeNumberBelongsIsReported() {
        String json = TOWERS.replace("\"cost\": 50", "\"cost\": 50.5");
        assertEquals("towers.json: tower 'gun', level 1: 'cost' must be a whole number (was 50.5)", towersError(json));
    }

    @Test
    void emptyLevelsListIsReported() {
        String json = TOWERS.replaceAll("(?s)\"levels\": \\[.*?\\]\\s*\\}", "\"levels\": [] }");
        assertEquals("towers.json: tower 'gun': 'levels' must contain at least one level", towersError(json));
    }

    @Test
    void duplicateIdsAreReported() {
        String twoEnemies = ENEMIES.replace("\"id\": \"tank\"", "\"id\": \"soldier\"");
        String message = assertThrows(DataException.class,
                () -> ContentLoader.parseContent(TOWERS, "towers.json", twoEnemies, "enemies.json")).getMessage();
        assertEquals("enemies.json: enemy 'soldier': duplicate id 'soldier'", message);
    }

    @Test
    void unknownEnemyInAWaveListsTheKnownOnes() {
        String json = LEVEL.replace("\"enemy\": \"tank\"", "\"enemy\": \"tnak\"");
        assertEquals("level.json: wave 2, group 2: unknown enemy 'tnak' (known: soldier, tank)", levelError(json));
    }

    @Test
    void zeroCountIsReported() {
        String json = LEVEL.replace("\"count\": 6", "\"count\": 0");
        assertEquals("level.json: wave 1, group 1: 'count' must be >= 1 (was 0)", levelError(json));
    }

    // ------------------------------------------------------------------------- new mechanics fields

    private static final String SPECIAL_TOWERS = """
            { "towers": [
              { "id": "rocket", "name": "Rocket", "projectileSpeed": 5, "turnSpeed": 200, "fireSound": "r.ogg",
                "targets": ["ground", "air"],
                "sprites": { "base": "b", "head": "h", "projectile": "p" },
                "levels": [ { "cost": 150, "range": 3, "fireRate": 0.6, "damage": 10, "splashRadius": 1 } ] },
              { "id": "frost", "name": "Frost", "projectileSpeed": 6, "turnSpeed": 300, "fireSound": "f.ogg",
                "sprites": { "base": "b", "head": "h", "projectile": "p" },
                "levels": [ { "cost": 90, "range": 2, "fireRate": 1.5, "damage": 1,
                              "slow": { "factor": 0.6, "seconds": 2 } } ] },
              { "id": "fear", "name": "Fear", "projectileSpeed": 6, "turnSpeed": 300, "fireSound": "x.ogg",
                "sprites": { "base": "b", "head": "h", "projectile": "p" },
                "levels": [ { "cost": 100, "range": 2, "fireRate": 0.5, "damage": 1, "knockback": 1.5 } ] },
              { "id": "tesla", "name": "Tesla", "projectileSpeed": 30, "turnSpeed": 600, "fireSound": "t.ogg",
                "sprites": { "base": "b", "head": "h", "projectile": "p" },
                "levels": [ { "cost": 130, "range": 2.5, "fireRate": 0.8, "damage": 5, "chain": { "count": 3, "jump": 1.5 } } ] },
              { "id": "snare", "name": "Snare", "projectileSpeed": 5, "turnSpeed": 360, "fireSound": "n.ogg",
                "sprites": { "base": "b", "head": "h", "projectile": "p" },
                "levels": [ { "cost": 90, "range": 2.5, "fireRate": 0.5, "damage": 1, "snare": 1.5 } ] },
              { "id": "flak", "name": "Flak", "projectileSpeed": 10, "turnSpeed": 720, "fireSound": "k.ogg",
                "targets": ["air"],
                "sprites": { "base": "b", "head": "h", "projectile": "p" },
                "levels": [ { "cost": 120, "range": 4.5, "fireRate": 0.8, "damage": 30 } ] }
            ] }
            """;

    @Test
    void loadsSplashSlowKnockbackAndAirTargeting() {
        List<TowerType> towers = ContentLoader.parseContent(SPECIAL_TOWERS, "towers.json", ENEMIES, "enemies.json").towers();
        TowerType rocket = towers.get(0), frost = towers.get(1), fear = towers.get(2);

        assertEquals(true, rocket.targetsGround());
        assertEquals(true, rocket.targetsAir());
        assertEquals(TILE, rocket.levels().get(0).splashRadius(), 0.001f, "1 tile");

        assertEquals(true, frost.targetsGround(), "'targets' is optional: ground only");
        assertEquals(false, frost.targetsAir());
        assertEquals(0.6f, frost.levels().get(0).slowFactor(), 0.001f);
        assertEquals(2f, frost.levels().get(0).slowSeconds(), 0.001f);

        assertEquals(1.5f * TILE, fear.levels().get(0).knockback(), 0.001f);
        assertEquals(1f, fear.levels().get(0).slowFactor(), 0.001f, "no 'slow' = factor 1 (no slow)");
        assertEquals(0f, fear.levels().get(0).splashRadius(), 0.001f);
        assertEquals(1, fear.levels().get(0).chainCount(), "no 'chain' = 1 (only the target)");
        assertEquals(0f, fear.levels().get(0).snareSeconds(), 0.001f);
    }

    @Test
    void loadsChainLightningAndSnare() {
        List<TowerType> towers = ContentLoader.parseContent(SPECIAL_TOWERS, "towers.json", ENEMIES, "enemies.json").towers();
        TowerType.Level tesla = towers.get(3).levels().get(0), snare = towers.get(4).levels().get(0);
        assertEquals(3, tesla.chainCount());
        assertEquals(1.5f * TILE, tesla.chainJump(), 0.001f, "the jump is in tiles");
        assertEquals(1.5f, snare.snareSeconds(), 0.001f, "the snare is in seconds");
    }

    @Test
    void loadsAnAirOnlyTower() {
        TowerType flak = ContentLoader.parseContent(SPECIAL_TOWERS, "towers.json", ENEMIES, "enemies.json").towers().get(5);
        assertEquals(true, flak.targetsAir());
        assertEquals(false, flak.targetsGround(), "[\"air\"] = air only");
        assertEquals(4.5f * TILE, flak.levels().get(0).range(), 0.001f);
    }

    @Test
    void chainOfOneIsReported() {
        String json = SPECIAL_TOWERS.replace("\"count\": 3", "\"count\": 1");
        assertEquals("towers.json: tower 'tesla', level 1, chain: 'count' must be >= 2 (was 1)", towersError(json));
    }

    @Test
    void chainWithSplashIsReported() {
        String json = SPECIAL_TOWERS.replace("\"damage\": 5, \"chain\"", "\"damage\": 5, \"splashRadius\": 1, \"chain\"");
        assertEquals("towers.json: tower 'tesla', level 1: can't have both 'splashRadius' and 'chain'", towersError(json));
    }

    @Test
    void flyersCanHaveATrailAndArmor() {
        String enemies = """
                { "enemies": [
                  { "id": "jet", "maxHp": 12, "speed": 5, "livesCost": 1, "reward": 8, "sprites": ["j"],
                    "flying": true, "trail": "fx_contrail" },
                  { "id": "fortress", "maxHp": 160, "speed": 0.8, "livesCost": 6, "reward": 80, "sprites": ["f"],
                    "flying": true, "armor": 5 }
                ] }
                """;
        List<EnemyType> list = ContentLoader.parseContent(TOWERS, "towers.json", enemies, "enemies.json").enemies();
        assertEquals(true, list.get(0).flying());
        assertEquals("fx_contrail", list.get(0).trailSprite());
        assertEquals(List.of("j", "fx_contrail"), list.get(0).allSprites(), "the trail is loaded with the body");
        assertEquals(true, list.get(1).flying());
        assertEquals(5, list.get(1).armor());
        assertEquals(null, list.get(1).trailSprite());
    }

    @Test
    void loadsArmorFlyingAndKnockbackImmunity() {
        String enemies = """
                { "enemies": [
                  { "id": "boss", "maxHp": 220, "speed": 0.55, "livesCost": 8, "reward": 120, "sprites": ["b"],
                    "armor": 4, "knockbackImmune": true, "snareImmune": true },
                  { "id": "plane", "maxHp": 25, "speed": 2, "livesCost": 2, "reward": 15, "sprites": ["p"], "flying": true },
                  { "id": "plain", "maxHp": 5, "speed": 1, "livesCost": 1, "reward": 1, "sprites": ["s"] }
                ] }
                """;
        List<EnemyType> list = ContentLoader.parseContent(TOWERS, "towers.json", enemies, "enemies.json").enemies();
        assertEquals(4, list.get(0).armor());
        assertEquals(true, list.get(0).knockbackImmune());
        assertEquals(true, list.get(0).snareImmune());
        assertEquals(true, list.get(1).flying());
        assertEquals(0, list.get(2).armor(), "all three are optional");
        assertEquals(false, list.get(2).flying());
        assertEquals(false, list.get(2).knockbackImmune());
        assertEquals(false, list.get(2).snareImmune());
    }

    @Test
    void hpMultiplierScalesEveryEnemyOfTheLevel() {
        GameContent content = content();
        LevelData level = ContentLoader.parseLevel(LEVEL.replace("\"waveClearBonus\": 30,", "\"waveClearBonus\": 30, \"hpMultiplier\": 1.5,"),
                "level.json", content);
        assertEquals(1.5f, level.hpMultiplier(), 0.001f);
        EnemyType soldier = level.waves().get(0).groups().get(0).type();
        assertEquals(15, soldier.maxHp(), "10 x 1.5");
        assertEquals(content.enemy("soldier").orElseThrow().reward(), soldier.reward(), "reward unchanged");
        assertSame(soldier, level.waves().get(1).groups().get(0).type(), "one scaled type per enemy id");
        assertEquals(60, level.waves().get(1).groups().get(1).type().maxHp(), "tank: 40 x 1.5");
    }

    @Test
    void hpMultiplierIsOptional() {
        LevelData level = ContentLoader.parseLevel(LEVEL, "level.json", content());
        assertEquals(1f, level.hpMultiplier(), 0.001f);
        assertEquals(10, level.waves().get(0).groups().get(0).type().maxHp());
    }

    @Test
    void tooSmallHpMultiplierIsReported() {
        String json = LEVEL.replace("\"waveClearBonus\": 30,", "\"waveClearBonus\": 30, \"hpMultiplier\": 0,");
        assertEquals("level.json: 'hpMultiplier' must be >= 0.1 (was 0)", levelError(json));
    }

    @Test
    void groupsMayNameAPath() {
        String level = LEVEL.replace("\"enemy\": \"tank\", \"count\": 1", "\"enemy\": \"tank\", \"path\": \"north\", \"count\": 1");
        LevelData data = ContentLoader.parseLevel(level, "level.json", content());
        assertEquals("north", data.waves().get(1).groups().get(1).path());
        assertEquals(null, data.waves().get(0).groups().get(0).path(), "no 'path' = the map's first path");
    }

    @Test
    void badTargetValueIsReported() {
        String json = SPECIAL_TOWERS.replace("[\"ground\", \"air\"]", "[\"ground\", \"water\"]");
        assertEquals("towers.json: tower 'rocket', target #2: must be \"ground\" or \"air\" (was \"water\")", towersError(json));
    }

    @Test
    void slowFactorOutOfRangeIsReported() {
        String json = SPECIAL_TOWERS.replace("\"factor\": 0.6", "\"factor\": 1.5");
        assertEquals("towers.json: tower 'frost', level 1, slow: 'factor' must be > 0 and <= 1 (was 1.5)", towersError(json));
    }

    @Test
    void nonBooleanFlagIsReported() {
        String enemies = ENEMIES.replace("\"reward\": 5,", "\"reward\": 5, \"flying\": \"yes\",");
        String message = assertThrows(DataException.class,
                () -> ContentLoader.parseContent(TOWERS, "towers.json", enemies, "enemies.json")).getMessage();
        assertEquals("enemies.json: enemy 'soldier': 'flying' must be true or false (was \"yes\")", message);
    }

    @Test
    void loadsTheLevelListInOrder() {
        List<LevelInfo> levels = ContentLoader.parseLevelList("""
                { "levels": [ { "id": "l1", "name": "One", "file": "data/levels/l1.json" },
                              { "id": "l2", "name": "Two", "file": "data/levels/l2.json" } ] }
                """, "levels.json");
        assertEquals(List.of(new LevelInfo("l1", "One", "data/levels/l1.json"),
                new LevelInfo("l2", "Two", "data/levels/l2.json")), levels);
    }

    @Test
    void duplicateLevelIdsAreReported() {
        String message = assertThrows(DataException.class, () -> ContentLoader.parseLevelList("""
                { "levels": [ { "id": "l1", "name": "One", "file": "a.json" },
                              { "id": "l1", "name": "Two", "file": "b.json" } ] }
                """, "levels.json")).getMessage();
        assertEquals("levels.json: level 'l1': duplicate id 'l1'", message);
    }

    @Test
    void brokenJsonIsReportedWithTheFileName() {
        String message = levelError("{ \"map\": ");
        assertEquals(true, message.startsWith("level.json: invalid JSON"), message);
    }
}
