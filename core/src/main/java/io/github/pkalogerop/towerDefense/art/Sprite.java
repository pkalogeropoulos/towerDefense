package io.github.pkalogerop.towerDefense.art;

import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;

/**
 * Something the game can draw at a map position, facing some direction. Two kinds:
 * <ul>
 *   <li><b>3D-rendered</b> (seen from our tilted camera): turning is done by picking the pre-rendered frame
 *       closest to the angle, never by rotating the image, so the light and the 3/4 view stay right. A
 *       single-frame tilted sprite (a tower body, a round UFO) is never rotated;</li>
 *   <li><b>flat</b> (seen straight down: older 2D sprites, rendered projectiles): one image, rotated.</li>
 * </ul>
 * The origin is the pixel that lands on the map position (for 3D sprites: the ground point under the model).
 */
public final class Sprite {

    private final TextureRegion[] frames;
    private final float originX, originY;
    private final float top;
    private final boolean spins;
    private final float spinOffsetDeg;

    /**
     * @param top           pixels above the origin where something stacked on this sprite goes (tower: its head)
     * @param spins         rotate the image to face the angle (flat sprites only)
     * @param spinOffsetDeg added to the angle when rotating (images that point up instead of right: -90)
     */
    public Sprite(TextureRegion[] frames, float originX, float originY, float top, boolean spins, float spinOffsetDeg) {
        if (frames.length == 0) throw new IllegalArgumentException("A sprite needs at least one frame");
        this.frames = frames.clone();
        this.originX = originX;
        this.originY = originY;
        this.top = top;
        this.spins = spins;
        this.spinOffsetDeg = spinOffsetDeg;
    }

    /** The image to show when facing {@code angleDeg}. */
    public TextureRegion frame(float angleDeg) {
        return frames[SpriteManifest.frameIndex(angleDeg, frames.length)];
    }

    /** Draws it with its origin on (x, y), facing {@code angleDeg}. Between batch.begin() and end(). */
    public void draw(Batch batch, float x, float y, float angleDeg) {
        draw(batch, x, y, angleDeg, 1f);
    }

    public void draw(Batch batch, float x, float y, float angleDeg, float scale) {
        TextureRegion r = frame(angleDeg);
        batch.draw(r, x - originX, y - originY, originX, originY, r.getRegionWidth(), r.getRegionHeight(),
                scale, scale, spins ? angleDeg + spinOffsetDeg : 0f);
    }

    public int frameCount() {
        return frames.length;
    }

    public float originX() {
        return originX;
    }

    public float originY() {
        return originY;
    }

    public float top() {
        return top;
    }

    public float width() {
        return frames[0].getRegionWidth();
    }

    public float height() {
        return frames[0].getRegionHeight();
    }
}
