package io.github.pkalogerop.towerDefense.effects;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class CloudShadowsTest {

    @Test
    void cloudsDriftWithTheWind() {
        CloudShadows sky = new CloudShadows(1, 3, 1280, 640);
        CloudShadows.Cloud c = sky.clouds().get(0);
        float x = c.x(), y = c.y();
        sky.update(1f); // clouds start inside the map: one second of wind (~15 units) never wraps them
        assertEquals(x + CloudShadows.WIND_X, c.x(), 1e-3f);
        assertEquals(y + CloudShadows.WIND_Y, c.y(), 1e-3f);
    }

    @Test
    void aCloudThatLeavesComesBackOnTheOtherSide() {
        CloudShadows sky = new CloudShadows(7, 3, 1280, 640);
        for (int i = 0; i < 60 * 600; i++) sky.update(1 / 60f); // ten minutes of wind
        for (CloudShadows.Cloud c : sky.clouds()) {
            float r = CloudShadows.radius(c);
            assertTrue(c.x() >= -r - 1 && c.x() <= 1280 + r + 1, "x stays around the map: " + c.x());
            assertTrue(c.y() >= -r - 1 && c.y() <= 640 + r + 1, "y stays around the map: " + c.y());
        }
    }

    @Test
    void theSameLevelHasTheSameSky() {
        CloudShadows a = new CloudShadows(3, 3, 1280, 640), b = new CloudShadows(3, 3, 1280, 640);
        for (int i = 0; i < 3; i++) assertEquals(a.clouds().get(i).x(), b.clouds().get(i).x());
    }
}
