package io.github.pkalogerop.towerDefense.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.badlogic.gdx.math.Vector2;
import io.github.pkalogerop.towerDefense.world.Wave.SpawnGroup;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Gold rules of {@link GameWorld}.
 *
 * <p>The tower types are defined HERE, not taken from towers.json: tests check the RULES, so changing a price
 * in the data file while balancing must never break them. (ShippedDataTest checks that the data is valid.)
 */
class EconomyTest {

    /** Costs 50 to build, +40 to level 2, +70 to level 3. */
    private static final TowerType GUN = new TowerType("gun", "Gun", 500f, 500f, List.of(
            new TowerType.Level(50, 160f, 3f, 2f),
            new TowerType.Level(40, 176f, 3.5f, 3f),
            new TowerType.Level(70, 192f, 4f, 4.5f)), "", "", "", "");
    /** Costs 120. */
    private static final TowerType CANNON = new TowerType("cannon", "Cannon", 500f, 500f, List.of(
            new TowerType.Level(120, 224f, 0.7f, 12f)), "", "", "", "");
    private static final int WAVE_BONUS = 30;

    /** 100 units long, walked at 100 units/s: an enemy escapes 1 second after spawning. */
    private static final List<Vector2> PATH = List.of(new Vector2(0, 0), new Vector2(100, 0));
    private static final EnemyType GRUNT = TestTypes.enemy("grunt", 10, 100f, 1, 5); // reward 5
    private static final BuildArea ANYWHERE = (col, row) -> true;

    private static GameWorld worldWithGold(int gold) {
        Wave twoGrunts = new Wave(List.of(new SpawnGroup(GRUNT, 2, 0.1f, 0f)));
        return new GameWorld(PATH, ANYWHERE, List.of(twoGrunts, twoGrunts), 10, gold, WAVE_BONUS);
    }

    @Test
    void buildingCostsGold() {
        GameWorld world = worldWithGold(200);
        assertTrue(world.buildTower(GUN, 5, 5));
        assertEquals(150, world.getGold());
    }

    @Test
    void cannotBuildWhatYouCannotAfford() {
        GameWorld world = worldWithGold(100);
        assertFalse(world.canAfford(CANNON.buildCost()));
        assertFalse(world.buildTower(CANNON, 5, 5)); // costs 120
        assertEquals(100, world.getGold());
        assertTrue(world.getTowers().isEmpty());
    }

    @Test
    void killsRewardGoldButEscapesDoNot() {
        GameWorld world = worldWithGold(0);
        world.startNextWave();
        world.update(0.01f);                        // first grunt spawned
        world.getEnemies().get(0).takeDamage(100);  // killed (stand-in for a tower)
        world.update(0.01f);
        assertEquals(5, world.getGold(), "kill reward");

        for (int i = 0; i < 200; i++) world.update(0.01f); // second grunt escapes, wave ends
        assertEquals(9, world.getLives());
        assertEquals(5 + WAVE_BONUS, world.getGold(), "no reward for the escape, plus the wave bonus");
        assertEquals(GameWorld.State.BETWEEN_WAVES, world.getState());
    }

    @Test
    void upgradesCostGoldAndImproveStats() {
        GameWorld world = worldWithGold(200);
        world.buildTower(GUN, 5, 5);                // 150 left
        Tower tower = world.towerAt(5, 5);

        assertEquals(40, tower.upgradeCost());
        assertTrue(world.upgradeTower(tower));                // 110 left
        assertEquals(110, world.getGold());
        assertEquals(2, tower.getLevel());
        assertEquals(3f, tower.damage(), 0.001f);
        assertEquals(176f, tower.range(), 0.001f);

        assertTrue(world.upgradeTower(tower));                // 40 left
        assertEquals(3, tower.getLevel());
        assertTrue(tower.isMaxLevel());
        assertFalse(world.upgradeTower(tower), "already max level");
        assertEquals(40, world.getGold());
    }

    @Test
    void cannotUpgradeWithoutGold() {
        GameWorld world = worldWithGold(60);
        world.buildTower(GUN, 5, 5);                // 10 left, upgrade costs 40
        Tower tower = world.towerAt(5, 5);
        assertFalse(world.upgradeTower(tower));
        assertEquals(1, tower.getLevel());
        assertEquals(10, world.getGold());
    }

    @Test
    void sellingRefunds70PercentOfEverythingSpentAndFreesTheTile() {
        GameWorld world = worldWithGold(200);
        world.buildTower(GUN, 5, 5);                // -50  -> 150
        Tower tower = world.towerAt(5, 5);
        world.upgradeTower(tower);                            // -40  -> 110, invested 90
        assertEquals(63, tower.sellValue());                  // 90 * 70%

        assertTrue(world.sellTower(tower));
        assertEquals(173, world.getGold());
        assertTrue(world.getTowers().isEmpty());
        assertTrue(world.canBuild(5, 5), "tile is free again");
        assertFalse(world.sellTower(tower), "can't sell the same tower twice");
        assertEquals(173, world.getGold());
    }
}
