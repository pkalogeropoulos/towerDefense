package io.github.pkalogerop.towerDefense.world;

import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import java.util.List;

/**
 * A route through the map: waypoints plus the distance from the start to each one.
 *
 * <p>Enemies only store "how far along the path am I" (a single number). Moving forward, being pushed back
 * by a Fear Tower, or asking "who is closest to the exit" all become simple arithmetic on that number;
 * this class turns a distance back into a position and a facing direction.
 */
public final class Path {

    private final Vector2[] points;
    /** cumulative[i] = distance from the start to points[i]; cumulative[0] = 0. */
    private final float[] cumulative;

    public Path(List<Vector2> waypoints) {
        if (waypoints.size() < 2) throw new IllegalArgumentException("a path needs at least 2 points");
        points = new Vector2[waypoints.size()];
        cumulative = new float[waypoints.size()];
        for (int i = 0; i < points.length; i++) {
            points[i] = new Vector2(waypoints.get(i));
            if (i > 0) cumulative[i] = cumulative[i - 1] + points[i - 1].dst(points[i]);
        }
    }

    public float length() {
        return cumulative[cumulative.length - 1];
    }

    /** Writes the point at {@code distance} from the start (clamped to the path) into {@code out}. */
    public Vector2 pointAt(float distance, Vector2 out) {
        int i = segmentAt(distance);
        float segmentLength = cumulative[i + 1] - cumulative[i];
        float t = segmentLength == 0 ? 0 : MathUtils.clamp((distance - cumulative[i]) / segmentLength, 0f, 1f);
        return out.set(points[i]).lerp(points[i + 1], t);
    }

    /** Direction of travel at {@code distance}, in degrees (0 = right, 90 = up). */
    public float angleAt(float distance) {
        int i = segmentAt(distance);
        Vector2 a = points[i], b = points[i + 1];
        return MathUtils.atan2(b.y - a.y, b.x - a.x) * MathUtils.radiansToDegrees;
    }

    /**
     * Index of the segment (points[i] to points[i+1]) containing {@code distance}. Exactly on a waypoint we
     * pick the segment that STARTS there, so an enemy standing on a corner already faces the new direction.
     */
    private int segmentAt(float distance) {
        int last = points.length - 2;
        for (int i = 0; i < last; i++) {
            if (distance < cumulative[i + 1]) return i;
        }
        return last;
    }

    /** Waypoints, for drawing. Do not modify. */
    public Vector2[] points() {
        return points;
    }
}
