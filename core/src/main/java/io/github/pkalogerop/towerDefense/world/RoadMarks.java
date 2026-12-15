package io.github.pkalogerop.towerDefense.world;

import com.badlogic.gdx.math.Vector2;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Where to paint the subtle entrance and exit marks of a level's ROADS.
 *
 * <p>Maps don't say which paths are roads and which are flight lanes, so the waves decide: a path is a road if
 * at least one ground (non-flying) group walks it. Flight lanes get no marks, so aircraft keep arriving from
 * unexpected directions. Roads that share an end (merging roads, one exit) are marked once.
 *
 * <p>Each mark sits half a tile inside the map edge, on the road, facing the direction of travel.
 */
public final class RoadMarks {

    /** One mark: centre, direction of travel in degrees (0 = right), and whether it is an exit. */
    public record Mark(float x, float y, float angleDeg, boolean exit) {
    }

    /** How far inside the map edge a mark sits (half a tile: the centre of the first road tile). */
    static final float INSET = 32f;
    /** Two marks closer than this are the same end of merged roads. */
    private static final float SAME_SPOT = 8f;
    /** Sampling step when looking for the map edge along a path. */
    private static final float STEP = 4f;

    private RoadMarks() {
    }

    /**
     * Names of the paths that ground enemies walk. A group without a path name walks the first path.
     *
     * @param pathNames the map's paths, in map order (the first is the default)
     */
    public static Set<String> groundPaths(List<String> pathNames, List<Wave> waves) {
        Set<String> ground = new LinkedHashSet<>();
        for (Wave wave : waves) {
            for (Wave.SpawnGroup group : wave.groups()) {
                if (group.type().flying()) continue;
                ground.add(group.path() != null ? group.path() : pathNames.get(0));
            }
        }
        return ground;
    }

    /** Entrance and exit marks of every ground path, inside a map of {@code mapWidth} x {@code mapHeight}. */
    public static List<Mark> compute(Map<String, List<Vector2>> paths, List<Wave> waves, float mapWidth, float mapHeight) {
        List<Mark> marks = new ArrayList<>();
        for (String name : groundPaths(new ArrayList<>(paths.keySet()), waves)) {
            List<Vector2> points = paths.get(name);
            if (points == null) continue; // unknown name: the level check reports it, nothing to mark
            Path path = new Path(points);
            addUnlessPresent(marks, markAt(path, entryDistance(path, mapWidth, mapHeight) + INSET, false));
            addUnlessPresent(marks, markAt(path, exitDistance(path, mapWidth, mapHeight) - INSET, true));
        }
        return marks;
    }

    private static Mark markAt(Path path, float distance, boolean exit) {
        float d = Math.max(0, Math.min(path.length(), distance));
        Vector2 p = path.pointAt(d, new Vector2());
        return new Mark(p.x, p.y, path.angleAt(d), exit);
    }

    /** Distance along the path where it first enters the map (0 if it starts inside). */
    static float entryDistance(Path path, float w, float h) {
        Vector2 p = new Vector2();
        for (float d = 0; d <= path.length(); d += STEP) {
            if (inside(path.pointAt(d, p), w, h)) return d;
        }
        return 0;
    }

    /** Distance along the path where it last leaves the map (its length if it ends inside). */
    static float exitDistance(Path path, float w, float h) {
        Vector2 p = new Vector2();
        for (float d = path.length(); d >= 0; d -= STEP) {
            if (inside(path.pointAt(d, p), w, h)) return d;
        }
        return path.length();
    }

    private static boolean inside(Vector2 p, float w, float h) {
        return p.x >= 0 && p.x <= w && p.y >= 0 && p.y <= h;
    }

    private static void addUnlessPresent(List<Mark> marks, Mark mark) {
        for (Mark m : marks) {
            if (m.exit() == mark.exit() && Vector2.dst(m.x(), m.y(), mark.x(), mark.y()) < SAME_SPOT) return;
        }
        marks.add(mark);
    }
}
