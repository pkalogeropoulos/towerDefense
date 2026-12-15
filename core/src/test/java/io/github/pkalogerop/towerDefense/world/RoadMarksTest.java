package io.github.pkalogerop.towerDefense.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.badlogic.gdx.math.Vector2;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class RoadMarksTest {

    private static final EnemyType WALKER = TestTypes.enemy("walker", 10, 1f, 1, 1);
    private static final EnemyType PLANE = new EnemyType("plane", 10, 1f, 1, 1, List.of(), 0, true, false);

    /** A 640 x 320 map; every path walks in from off-map and out again, like the real maps. */
    private static final float W = 640, H = 320;

    private static Map<String, List<Vector2>> paths() {
        Map<String, List<Vector2>> paths = new LinkedHashMap<>();
        paths.put("road", List.of(new Vector2(-32, 96), new Vector2(672, 96)));               // west -> east
        paths.put("north", List.of(new Vector2(224, 352), new Vector2(224, 96), new Vector2(672, 96))); // merges into road
        paths.put("air", List.of(new Vector2(-32, 224), new Vector2(672, 224)));
        return paths;
    }

    private static Wave wave(Wave.SpawnGroup... groups) {
        return new Wave(List.of(groups));
    }

    @Test
    void onlyPathsWalkedByGroundEnemiesAreRoads() {
        List<Wave> waves = List.of(
                wave(new Wave.SpawnGroup(WALKER, 1, 0, 0, null),            // no name: the first path
                     new Wave.SpawnGroup(PLANE, 1, 0, 0, "air")),
                wave(new Wave.SpawnGroup(PLANE, 1, 0, 0, "north")));       // only planes on "north"
        assertEquals(Set.of("road"), RoadMarks.groundPaths(List.of("road", "north", "air"), waves));
    }

    @Test
    void marksSitHalfATileInsideTheEdgeFacingTheWayEnemiesWalk() {
        List<Wave> waves = List.of(wave(new Wave.SpawnGroup(WALKER, 1, 0, 0, "road")));
        List<RoadMarks.Mark> marks = RoadMarks.compute(paths(), waves, W, H);
        assertEquals(2, marks.size());

        RoadMarks.Mark entrance = marks.get(0), exit = marks.get(1);
        assertFalse(entrance.exit());
        assertEquals(32f, entrance.x(), 4.1f, "half a tile inside the left edge");
        assertEquals(96f, entrance.y(), 0.01f);
        assertEquals(0f, entrance.angleDeg(), 0.01f, "facing right, the walking direction");

        assertTrue(exit.exit());
        assertEquals(W - 32f, exit.x(), 4.1f, "half a tile inside the right edge");
    }

    @Test
    void mergedRoadsShareOneExitMarkAndFlightLanesGetNone() {
        List<Wave> waves = List.of(wave(
                new Wave.SpawnGroup(WALKER, 1, 0, 0, "road"),
                new Wave.SpawnGroup(WALKER, 1, 0, 0, "north"),
                new Wave.SpawnGroup(PLANE, 1, 0, 0, "air")));
        List<RoadMarks.Mark> marks = RoadMarks.compute(paths(), waves, W, H);
        assertEquals(2, marks.stream().filter(m -> !m.exit()).count(), "two entrances");
        assertEquals(1, marks.stream().filter(RoadMarks.Mark::exit).count(), "one shared exit");
        assertTrue(marks.stream().noneMatch(m -> Math.abs(m.y() - 224) < 1), "nothing on the flight lane");

        RoadMarks.Mark north = marks.stream().filter(m -> !m.exit() && m.x() == 224).findFirst().orElseThrow();
        assertEquals(H - 32f, north.y(), 4.1f, "half a tile below the top edge");
        assertEquals(-90f, north.angleDeg(), 0.01f, "facing down");
    }
}
