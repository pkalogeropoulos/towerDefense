package io.github.pkalogerop.towerDefense.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.badlogic.gdx.math.Vector2;
import io.github.pkalogerop.towerDefense.world.Wave.SpawnGroup;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Armor, slow, knockback, splash, air/ground targeting and multiple paths. */
class MechanicsTest {

    private static final float EPS = 0.01f;
    /** A straight 1000-unit road along y = 0. */
    private static final List<Vector2> ROAD = List.of(new Vector2(0, 0), new Vector2(1000, 0));

    private static EnemyType enemy(int armor, boolean flying, boolean immune) {
        return new EnemyType("e", 100, 100f, 1, 0, List.of(), armor, flying, immune);
    }

    private static Enemy walker() {
        return new Enemy(enemy(0, false, false), ROAD);
    }

    // ------------------------------------------------------------------------------------- armor

    @Test
    void armorReducesEveryHitButAtLeastOneDamageGetsThrough() {
        Enemy armored = new Enemy(enemy(2, false, false), ROAD);
        armored.takeDamage(5);
        assertEquals(97, armored.getHp(), EPS, "5 - 2 armor = 3");
        armored.takeDamage(2);
        assertEquals(96, armored.getHp(), EPS, "2 - 2 = 0, but a hit always does at least 1");
        armored.takeDamage(0);
        assertEquals(96, armored.getHp(), EPS, "a zero-damage hit (pure slow) does nothing");
    }

    // ------------------------------------------------------------------------------------- slow

    @Test
    void slowHalvesSpeedUntilItExpires() {
        Enemy e = walker();
        e.applySlow(0.5f, 2f);
        e.update(1f);
        assertEquals(50, e.getDistanceTravelled(), EPS, "half speed while slowed");
        assertTrue(e.isSlowed());
        e.update(1f); // the slow runs out during this second; speed is applied after the timer update
        assertFalse(e.isSlowed());
        e.update(1f);
        assertEquals(50 + 100 + 100, e.getDistanceTravelled(), EPS, "full speed again");
    }

    @Test
    void slowsDontStackTheStrongestWins() {
        Enemy e = walker();
        e.applySlow(0.5f, 2f);
        e.applySlow(0.8f, 5f); // weaker: ignored, even though it lasts longer
        e.update(1f);
        assertEquals(50, e.getDistanceTravelled(), EPS, "the stronger slow (0.5) applies");
        e.update(1.5f); // the 0.5 slow ends here; had the 0.8 replaced it, we'd still be slowed (+120, not +150)
        assertEquals(50 + 150, e.getDistanceTravelled(), EPS);
        assertFalse(e.isSlowed(), "the weaker, longer slow was never stored");

        e.applySlow(0.5f, 2f);
        e.applySlow(0.25f, 2f); // stronger: replaces
        e.update(1f);
        assertEquals(200 + 25, e.getDistanceTravelled(), EPS);
    }

    // ------------------------------------------------------------------------------------- knockback

    @Test
    void knockbackPushesBackAlongThePathButNeverBeforeTheStart() {
        Enemy e = walker();
        e.update(3f); // at 300
        assertTrue(e.pushBack(120));
        e.update(1f); // long enough for the whole slide
        assertEquals(180, e.getDistanceTravelled(), EPS);
        assertEquals(180, e.getPosition().x, EPS, "position follows the distance");

        Enemy nearStart = walker();
        nearStart.update(0.5f); // at 50
        assertTrue(nearStart.pushBack(120));
        nearStart.update(1f);
        assertEquals(0, nearStart.getDistanceTravelled(), EPS, "clamped at the start of the path");
        assertFalse(nearStart.isBeingPushed(), "the rest of the push is dropped at the start");
    }

    @Test
    void knockbackIsASlideNotAJump() {
        Enemy e = walker();
        e.update(3f); // at 300
        e.pushBack(120);
        assertEquals(300, e.getDistanceTravelled(), EPS, "nothing moves at the moment of the hit");

        e.update(1 / 60f);
        float expected = 300 - 120 * (1 - (float) Math.exp(-Enemy.PUSH_EASE / 60f)); // ease-out: about 22 units
        assertEquals(expected, e.getDistanceTravelled(), EPS, "one frame covers only part of the push");
        assertTrue(e.isBeingPushed());
    }

    @Test
    void knockbackSlideIsTheSameAtAnyFrameRate() {
        Enemy oneBigStep = walker(), tenSmallSteps = walker();
        oneBigStep.update(3f);
        tenSmallSteps.update(3f);
        oneBigStep.pushBack(120);
        tenSmallSteps.pushBack(120);

        oneBigStep.update(0.1f);
        for (int i = 0; i < 10; i++) tenSmallSteps.update(0.01f);
        assertEquals(oneBigStep.getDistanceTravelled(), tenSmallSteps.getDistanceTravelled(), EPS);
    }

    @Test
    void enemiesDontWalkForwardWhileSlidingBack() {
        Enemy e = walker();
        e.update(3f);
        e.pushBack(120);
        int frames = 0;
        while (e.isBeingPushed()) {
            e.update(1 / 60f);
            frames++;
        }
        assertEquals(180, e.getDistanceTravelled(), EPS, "exactly the push: no walking mixed in");
        assertTrue(frames > 5 && frames < 60, "visible but short: took " + frames + " frames");
        e.update(1f);
        assertEquals(280, e.getDistanceTravelled(), EPS, "walks normally again afterwards");
    }

    @Test
    void knockbackHasAnImmunityWindowSoEnemiesCantBeLockedForever() {
        Enemy e = walker();
        e.update(5f); // at 500
        assertTrue(e.pushBack(100));
        assertFalse(e.pushBack(100), "immune right after a push");
        e.update(Enemy.KNOCKBACK_IMMUNITY_SECONDS - 0.1f);
        assertFalse(e.pushBack(100), "still immune just before the window ends");
        e.update(0.2f);
        assertTrue(e.pushBack(100), "pushable again after the window");
    }

    @Test
    void bossesIgnoreKnockback() {
        Enemy boss = new Enemy(enemy(0, false, true), ROAD);
        boss.update(3f);
        assertFalse(boss.pushBack(100));
        assertEquals(300, boss.getDistanceTravelled(), EPS);
    }

    @Test
    void knockbackAcrossACornerFollowsThePathBackwards() {
        // 100 right, then 100 up: an enemy 50 units up the second leg, pushed back 100, ends 50 before the corner.
        Enemy e = new Enemy(enemy(0, false, false), List.of(new Vector2(0, 0), new Vector2(100, 0), new Vector2(100, 100)));
        e.update(1.5f);
        assertEquals(100, e.getPosition().x, EPS);
        assertEquals(50, e.getPosition().y, EPS);
        e.pushBack(100);
        e.update(1f);
        assertEquals(50, e.getPosition().x, EPS);
        assertEquals(0, e.getPosition().y, EPS);
        assertEquals(0, e.getAngleDeg(), EPS, "facing along the first leg again");
    }

    // ------------------------------------------------------------------------------------- splash

    private static final TowerType ROCKET = new TowerType("rocket", "Rocket", 10_000f, TestTypes.INSTANT_TURN,
            List.of(new TowerType.Level(0, 500f, 1f, 10f, 64f, 1f, 0f, 0f)), "", "", "", "", true, true);

    @Test
    void splashHitsEveryEnemyInTheRadiusAndNobodyOutside() {
        Enemy target = new Enemy(enemy(0, false, false), List.of(new Vector2(300, 0), new Vector2(1000, 0)));
        Enemy near = new Enemy(enemy(0, false, false), List.of(new Vector2(350, 0), new Vector2(1000, 0))); // 50 away
        Enemy far = new Enemy(enemy(0, false, false), List.of(new Vector2(380, 0), new Vector2(1000, 0)));  // 80 away
        Projectile rocket = new Projectile(ROCKET, Projectile.Hit.of(ROCKET.levels().get(0)), new Vector2(0, 0), target);

        rocket.update(1f, List.of(target, near, far), e -> { });
        assertTrue(rocket.isDone() && rocket.hasHit());
        assertEquals(90, target.getHp(), EPS);
        assertEquals(90, near.getHp(), EPS, "inside the 64-unit radius");
        assertEquals(100, far.getHp(), EPS, "outside the radius");
    }

    @Test
    void splashExplodesEvenIfTheTargetDiedOnTheWay() {
        Enemy target = new Enemy(enemy(0, false, false), List.of(new Vector2(300, 0), new Vector2(1000, 0)));
        Enemy bystander = new Enemy(enemy(0, false, false), List.of(new Vector2(310, 0), new Vector2(1000, 0)));
        Projectile rocket = new Projectile(ROCKET, Projectile.Hit.of(ROCKET.levels().get(0)), new Vector2(0, 0), target);
        target.takeDamage(1000); // killed by another tower first
        rocket.update(1f, List.of(target, bystander), e -> { });
        assertTrue(rocket.hasHit(), "a rocket still explodes");
        assertEquals(90, bystander.getHp(), EPS);
    }

    @Test
    void knockbackShotsReportWhoWasPushed() {
        TowerType fear = new TowerType("fear", "Fear", 10_000f, TestTypes.INSTANT_TURN,
                List.of(new TowerType.Level(0, 500f, 1f, 1f, 0f, 1f, 0f, 64f)), "", "", "", "");
        Enemy e = walker();
        e.update(3f);
        List<Enemy> pushed = new ArrayList<>();
        new Projectile(fear, Projectile.Hit.of(fear.levels().get(0)), new Vector2(0, 0), e).update(1f, List.of(e), pushed::add);
        assertEquals(List.of(e), pushed);
        e.update(1f); // let the slide finish
        assertEquals(300 - 64, e.getDistanceTravelled(), EPS);
    }

    // ------------------------------------------------------------------------------------- chain lightning

    /** Damage 10, chains to {@code count} enemies at most 100 units apart; ground only. */
    private static TowerType tesla(int count) {
        return new TowerType("tesla", "Tesla", 10_000f, TestTypes.INSTANT_TURN,
                List.of(new TowerType.Level(0, 500f, 1f, 10f, 0f, 1f, 0f, 0f, count, 100f, 0f)), "", "", "", "");
    }

    /** A standing enemy at (x, 0): on a path that starts there. */
    private static Enemy at(float x, EnemyType type) {
        return new Enemy(type, List.of(new Vector2(x, 0), new Vector2(x + 1000, 0)));
    }

    private static Projectile zap(TowerType tower, Enemy target, List<Enemy> all) {
        Projectile p = new Projectile(tower, Projectile.Hit.of(tower.levels().get(0)), new Vector2(0, 0), target);
        p.update(1f, all, e -> { });
        return p;
    }

    @Test
    void chainHitsExactlyCountEnemiesWithTheSameDamage() {
        EnemyType plain = enemy(0, false, false);
        Enemy a = at(300, plain), b = at(380, plain), c = at(460, plain), d = at(540, plain); // a column, 80 apart
        Projectile p = zap(tesla(3), a, List.of(a, b, c, d));
        assertEquals(List.of(a, b, c), p.getChain(), "target first, then down the line");
        assertEquals(90, a.getHp(), EPS);
        assertEquals(90, b.getHp(), EPS, "same damage for every enemy in the chain");
        assertEquals(90, c.getHp(), EPS);
        assertEquals(100, d.getHp(), EPS, "the 4th is not hit by a chain of 3");
    }

    @Test
    void chainJumpsToTheNearestEnemyAndNeverTwiceToTheSame() {
        EnemyType plain = enemy(0, false, false);
        Enemy a = at(300, plain), far = at(390, plain), near = at(340, plain);
        Projectile p = zap(tesla(5), a, List.of(a, far, near));
        assertEquals(List.of(a, near, far), p.getChain(), "nearest first; only 3 enemies, so the chain stops at 3");
        assertEquals(90, near.getHp(), EPS, "hit once, not again on the way back");
    }

    @Test
    void chainStopsWhenTheNextEnemyIsOutOfJumpRange() {
        EnemyType plain = enemy(0, false, false);
        Enemy a = at(300, plain), b = at(380, plain), tooFar = at(500, plain); // 120 > 100 from b
        Projectile p = zap(tesla(3), a, List.of(a, b, tooFar));
        assertEquals(List.of(a, b), p.getChain());
        assertEquals(100, tooFar.getHp(), EPS);
    }

    @Test
    void chainSkipsEnemiesTheTowerCantTargetAndArmorAppliesPerEnemy() {
        Enemy a = at(300, enemy(0, false, false));
        Enemy plane = at(340, enemy(0, true, false));    // nearest, but a ground-only Tesla can't hit it
        Enemy armored = at(380, enemy(4, false, false));
        Projectile p = zap(tesla(3), a, List.of(a, plane, armored));
        assertEquals(List.of(a, armored), p.getChain());
        assertEquals(100, plane.getHp(), EPS);
        assertEquals(94, armored.getHp(), EPS, "10 - 4 armor");
    }

    @Test
    void chainGoesThroughAnEnemyItKills() {
        EnemyType weak = new EnemyType("w", 5, 100f, 1, 0, List.of());
        Enemy a = at(300, weak), b = at(380, enemy(0, false, false));
        Projectile p = zap(tesla(3), a, List.of(a, b));
        assertTrue(a.isDead());
        assertEquals(List.of(a, b), p.getChain(), "the bolt still jumps on from the enemy it killed");
    }

    // ------------------------------------------------------------------------------------- snare

    @Test
    void snareHoldsTheEnemyInPlaceThenItWalksOn() {
        Enemy e = walker();
        e.update(1f); // at 100
        assertTrue(e.applySnare(2f));
        e.update(1.5f);
        assertEquals(100, e.getDistanceTravelled(), EPS, "pinned");
        assertTrue(e.isSnared());
        e.update(1f); // 0.5 s still pinned, then 0.5 s walking
        assertEquals(150, e.getDistanceTravelled(), EPS, "walks only for the free part of the frame");
        assertFalse(e.isSnared());
    }

    @Test
    void snaresDontStackTheLongerOneWins() {
        Enemy e = walker();
        e.applySnare(2f);
        e.applySnare(1f); // shorter: ignored
        e.update(1.5f);
        assertTrue(e.isSnared(), "the 2 s snare still holds");
        e.applySnare(1f); // 0.5 s left, the new one is longer: extends to 1 s
        e.update(0.9f);
        assertTrue(e.isSnared());
        e.update(0.2f);
        assertFalse(e.isSnared());
    }

    @Test
    void enemiesBreakFreeAndCantBeNettedAgainRightAway() {
        Enemy e = walker();
        e.applySnare(1f);
        e.update(1f); // breaks free at the end of this step
        assertFalse(e.applySnare(1f), "immune right after breaking free");
        e.update(Enemy.SNARE_IMMUNITY_SECONDS - 0.1f);
        assertFalse(e.applySnare(1f), "still immune just before the window ends");
        e.update(0.2f);
        assertTrue(e.applySnare(1f), "can be netted again");
    }

    @Test
    void bossesIgnoreSnares() {
        Enemy boss = new Enemy(enemy(0, false, true), ROAD);
        assertFalse(boss.applySnare(2f));
        boss.update(1f);
        assertEquals(100, boss.getDistanceTravelled(), EPS);
    }

    @Test
    void aSnaredEnemyCanStillBePushedBack() {
        Enemy e = walker();
        e.update(3f); // at 300
        e.applySnare(5f);
        assertTrue(e.pushBack(100));
        e.update(1f);
        assertEquals(200, e.getDistanceTravelled(), EPS, "slides back while netted");
        e.update(1f);
        assertEquals(200, e.getDistanceTravelled(), EPS, "and stays pinned there");
    }

    @Test
    void snareShotsNetTheirTarget() {
        TowerType snare = new TowerType("snare", "Snare", 10_000f, TestTypes.INSTANT_TURN,
                List.of(new TowerType.Level(0, 500f, 1f, 1f, 0f, 1f, 0f, 0f, 1, 0f, 2f)), "", "", "", "");
        Enemy e = walker();
        e.update(1f);
        new Projectile(snare, Projectile.Hit.of(snare.levels().get(0)), new Vector2(0, 0), e).update(1f);
        assertTrue(e.isSnared());
        assertEquals(99, e.getHp(), EPS);
    }

    // ------------------------------------------------------------------------------------- air / ground

    @Test
    void groundTowersIgnoreAircraftAndAirTowersShootThem() {
        Enemy plane = new Enemy(enemy(0, true, false), List.of(new Vector2(60, 32), new Vector2(1000, 32)));
        TowerType groundOnly = TestTypes.tower("cannon", 200f, 1f, 1f, 1000f);
        TowerType antiAir = new TowerType("aa", "AA", 1000f, TestTypes.INSTANT_TURN,
                List.of(new TowerType.Level(0, 200f, 1f, 1f)), "", "", "", "", false, true);
        List<Projectile> shots = new ArrayList<>();

        Tower cannon = new Tower(groundOnly, 0, 0);
        cannon.update(0.01f, List.of(plane), shots::add);
        assertNull(cannon.getTarget());

        Tower aa = new Tower(antiAir, 0, 0);
        aa.update(0.01f, List.of(plane, walker()), shots::add);
        assertSame(plane, aa.getTarget(), "air-only tower picks the plane and ignores the walker");

        // Flak: with only ground troops in range it never shoots at all.
        Tower flak = new Tower(antiAir, 0, 0);
        List<Projectile> flakShots = new ArrayList<>();
        for (int i = 0; i < 100; i++) flak.update(0.05f, List.of(walker()), flakShots::add);
        assertNull(flak.getTarget());
        assertTrue(flakShots.isEmpty(), "air-only towers never fire at ground troops");
    }

    /**
     * Regression test for a bug found by the Sky Lane bot run: towers compared distance WALKED, so on a level
     * with a long road and a short air lane they shot road enemies while planes about to escape flew past.
     */
    @Test
    void towersTargetTheEnemyClosestToItsExitEvenOnDifferentPaths() {
        // Long road: walked 300 of 1000 (700 left). Short lane: walked 100 of 150 (50 left: about to escape).
        Enemy onLongRoad = new Enemy(enemy(0, false, false), List.of(new Vector2(-250, 32), new Vector2(750, 32)));
        onLongRoad.update(3f);
        Enemy nearExit = new Enemy(enemy(0, false, false), List.of(new Vector2(-50, 64), new Vector2(100, 64)));
        nearExit.update(1f);
        Tower tower = new Tower(TestTypes.tower("t", 500f, 1f, 1f, 1000f), 0, 0);
        tower.update(0.01f, List.of(onLongRoad, nearExit), p -> { });
        assertSame(nearExit, tower.getTarget(), "less distance left wins, even though it walked less");
    }

    // ------------------------------------------------------------------------------------- several paths

    @Test
    void groupsSpawnOnTheirNamedPath() {
        Map<String, List<Vector2>> paths = new LinkedHashMap<>();
        paths.put("west", List.of(new Vector2(0, 100), new Vector2(500, 100)));
        paths.put("north", List.of(new Vector2(250, 600), new Vector2(250, 100)));
        EnemyType grunt = TestTypes.enemy("grunt", 10, 100f, 1, 0);
        Wave wave = new Wave(List.of(new SpawnGroup(grunt, 1, 0f, 0f, "north"), new SpawnGroup(grunt, 1, 0f, 0f)));
        GameWorld world = new GameWorld(paths, (c, r) -> true, List.of(wave), 10, 0, 0);

        world.startNextWave();
        world.update(0.001f);
        assertEquals(2, world.getEnemies().size());
        assertEquals(250, world.getEnemies().get(0).getPosition().x, 0.5f, "named path: north");
        assertEquals(600, world.getEnemies().get(0).getPosition().y, 0.5f);
        assertEquals(100, world.getEnemies().get(1).getPosition().y, 0.5f, "no name: the first path (west)");
    }

    @Test
    void unknownPathNamesAreRejectedWhenTheLevelStarts() {
        EnemyType grunt = TestTypes.enemy("grunt", 10, 100f, 1, 0);
        Wave wave = new Wave(List.of(new SpawnGroup(grunt, 1, 0f, 0f, "sky")));
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> new GameWorld(Map.of("road", ROAD), (c, r) -> true, List.of(wave), 10, 0, 0));
        assertEquals("wave 1: unknown path 'sky' (the map has: road)", e.getMessage());
    }
}
