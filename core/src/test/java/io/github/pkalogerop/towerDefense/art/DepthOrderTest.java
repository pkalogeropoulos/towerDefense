package io.github.pkalogerop.towerDefense.art;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class DepthOrderTest {

    @Test
    void thingsHigherUpTheScreenAreDrawnFirst() {
        assertTrue(DepthOrder.compare(300, 0, 200, 0) < 0, "y 300 is behind y 200");
        assertTrue(DepthOrder.compare(200, 0, 300, 0) > 0);
    }

    @Test
    void roundingNoiseDoesNotCountAndTheOneAheadIsInFront() {
        // Enemies in a row on a road: same height give or take path rounding noise.
        assertTrue(DepthOrder.compare(480f, 100f, 479.9993f, 140f) < 0, "the one further along (140) is drawn later");
        assertTrue(DepthOrder.compare(479.9993f, 140f, 480f, 100f) > 0, "whichever order they are compared in");
        assertEquals(0, DepthOrder.compare(352f, 0f, 352f, 0f), "two still things at the same spot: a tie");
    }

    @Test
    void enemiesMarchingUpTheScreenKeepTheirOrderEveryFrame() {
        // A column walking up: the leader is higher (behind). Half a unit apart, the order must never change,
        // whatever the exact heights (coarse rounding made such pairs swap back and forth).
        for (int frame = 0; frame < 600; frame++) {
            float leaderY = 400f + frame * 0.37f, followerY = leaderY - 0.53f;
            assertTrue(DepthOrder.compare(leaderY, 200f + frame, followerY, 180f + frame) < 0, "frame " + frame);
        }
    }

    @Test
    void theOrderNeverFlipsWhileARowMarchesTogether() {
        // Two enemies walking side by side at the same speed: their order stays the same every frame,
        // even though their y wobbles by a hair (as positions computed along a path do).
        int first = Integer.signum(DepthOrder.compare(352f, 10f, 352f, 40f));
        for (int frame = 0; frame < 600; frame++) {
            float wobbleA = (frame % 7) * 1e-4f, wobbleB = (frame % 5) * -1e-4f, step = frame * 1.5f;
            assertEquals(first, Integer.signum(DepthOrder.compare(352f + wobbleA, 10f + step, 352f + wobbleB, 40f + step)));
        }
    }
}
