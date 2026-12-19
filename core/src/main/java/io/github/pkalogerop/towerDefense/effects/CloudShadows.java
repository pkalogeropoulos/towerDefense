package io.github.pkalogerop.towerDefense.effects;

import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * A few big, very faint cloud shadows drifting slowly across the map with the wind: an outdoor, living feel
 * for almost no cost. A cloud that drifts off one side comes back in on the other, so there are always some.
 * Pure state (positions) plus a draw method; seeded, so a level always starts with the same sky.
 */
public final class CloudShadows {

    /** One cloud: centre (world units), size (how many times the cloud image), and a fixed turn. */
    public static final class Cloud {
        float x, y;
        final float scale, rotation;

        Cloud(float x, float y, float scale, float rotation) {
            this.x = x;
            this.y = y;
            this.scale = scale;
            this.rotation = rotation;
        }

        public float x() {
            return x;
        }

        public float y() {
            return y;
        }
    }

    /** Wind, in world units per second: slow, to the right and a little down the screen. */
    public static final float WIND_X = 14f, WIND_Y = -5f;
    /** The cloud image's size in world units before scaling (it is a 64-unit effect image). */
    static final float IMAGE_SIZE = 64f;
    static final float MIN_SCALE = 4.5f, MAX_SCALE = 7f;

    private final List<Cloud> clouds = new ArrayList<>();
    private final float width, height;

    /** {@code count} clouds spread over a {@code width} x {@code height} map. */
    public CloudShadows(long seed, int count, float width, float height) {
        this.width = width;
        this.height = height;
        Random r = new Random(seed);
        for (int i = 0; i < count; i++) {
            clouds.add(new Cloud(r.nextFloat() * width, r.nextFloat() * height,
                    MIN_SCALE + r.nextFloat() * (MAX_SCALE - MIN_SCALE), r.nextFloat() * 360f));
        }
    }

    /** Drifts every cloud with the wind; one that has fully left the map re-enters on the opposite side. */
    public void update(float delta) {
        for (Cloud c : clouds) {
            c.x += WIND_X * delta;
            c.y += WIND_Y * delta;
            float half = radius(c);
            if (c.x - half > width) c.x -= width + 2 * half;
            if (c.x + half < 0) c.x += width + 2 * half;
            if (c.y - half > height) c.y -= height + 2 * half;
            if (c.y + half < 0) c.y += height + 2 * half;
        }
    }

    /** Half the cloud's size in world units. */
    static float radius(Cloud c) {
        return IMAGE_SIZE * c.scale / 2f;
    }

    public List<Cloud> clouds() {
        return clouds;
    }

    /** Draws the shadows with the given opacity. Between batch.begin() and end(); leaves the colour white. */
    public void draw(Batch batch, TextureRegion image, float alpha) {
        batch.setColor(1f, 1f, 1f, alpha);
        for (Cloud c : clouds) {
            float size = IMAGE_SIZE * c.scale, half = size / 2f;
            batch.draw(image, c.x - half, c.y - half, half, half, size, size, 1f, 1f, c.rotation);
        }
        batch.setColor(1f, 1f, 1f, 1f);
    }
}
