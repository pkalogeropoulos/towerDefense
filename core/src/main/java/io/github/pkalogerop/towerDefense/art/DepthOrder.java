package io.github.pkalogerop.towerDefense.art;

/**
 * Back-to-front drawing order for the 3/4 view: things further up the screen (bigger map y) are drawn first, so
 * nearer ones overlap them.
 *
 * <p>Two things at the SAME height need a fixed rule too, or they swap places from frame to frame (flicker):
 * enemies marching in a row along a road all have the same y, and positions computed along a path carry tiny
 * rounding noise (479.9993 vs 480). So heights are compared rounded to {@link #PRECISION} (the noise doesn't
 * count, real differences do), and level ties go by how far along its road each one is: the one ahead is drawn
 * in front. Two enemies then only swap when one really overtakes the other or turns a corner.
 *
 * <p>The precision must stay fine: with coarse rounding (say whole units), two enemies marching UP the screen
 * half a unit apart would be "level" one frame (ahead = in front) and not the next (higher = behind), and swap
 * back and forth.
 */
public final class DepthOrder {

    /** Heights closer than this (world units) count as level: well above path rounding noise (~0.001). */
    public static final float PRECISION = 0.01f;

    private DepthOrder() {
    }

    /**
     * Compares two drawables: negative if the first is drawn first (behind).
     *
     * @param y1,y2         map y of each one's ground point
     * @param along1,along2 tie-breaker for equal heights: distance travelled for enemies (0 for things that
     *                      don't move); the bigger one is drawn later, in front
     */
    public static int compare(float y1, float along1, float y2, float along2) {
        int byHeight = Long.compare(Math.round(y2 / PRECISION), Math.round(y1 / PRECISION)); // higher: first
        return byHeight != 0 ? byHeight : Float.compare(along1, along2);
    }
}
