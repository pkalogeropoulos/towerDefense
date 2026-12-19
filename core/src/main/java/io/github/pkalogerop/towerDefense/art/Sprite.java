package io.github.pkalogerop.towerDefense.art;

import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;

/**
 * Something the game can draw at a map position, facing some direction. Two kinds:
 * <ul>
 *   <li><b>3D-rendered</b> (seen from our tilted camera): turning is done by picking the pre-rendered frame
 *       closest to the angle, never by rotating the image, so the light and the 3/4 view stay right. A
 *       single-frame tilted sprite (a tower body, a round UFO) is never rotated;</li>
 *   <li><b>flat</b> (seen straight down: rendered projectiles, the drawn orbs and net): one image, rotated.</li>
 * </ul>
 * The origin is the pixel that lands on the map position (for 3D sprites: the ground point under the model).
 */
public final class Sprite {

    private final TextureRegion[] frames;
    private final float originX, originY;
    private final float top;
    private final boolean spins;
    private final float spinOffsetDeg;
    private final float muzzleX, muzzleY;
    /** Game units per image pixel: 0.5 for images with twice the detail they are drawn with. */
    private final float unitsPerTexel;

    /**
     * @param top           pixels above the origin where something stacked on this sprite goes (tower: its head)
     * @param spins         rotate the image to face the angle (flat sprites only)
     * @param spinOffsetDeg added to the angle when rotating (images that point up instead of right: -90)
     */
    public Sprite(TextureRegion[] frames, float originX, float originY, float top, boolean spins, float spinOffsetDeg) {
        this(frames, originX, originY, top, spins, spinOffsetDeg, 0, 0, 1);
    }

    /**
     * @param muzzleX,muzzleY turret heads: where the barrel ends when facing right (game units from the origin, y up)
     * @param unitsPerTexel   game units per image pixel (0.5: a 2x-detailed image drawn at half its pixel size).
     *                        Origin, top and muzzle are game units.
     */
    public Sprite(TextureRegion[] frames, float originX, float originY, float top, boolean spins, float spinOffsetDeg,
                  float muzzleX, float muzzleY, float unitsPerTexel) {
        if (frames.length == 0) throw new IllegalArgumentException("A sprite needs at least one frame");
        this.frames = frames.clone();
        this.originX = originX;
        this.originY = originY;
        this.top = top;
        this.spins = spins;
        this.spinOffsetDeg = spinOffsetDeg;
        this.muzzleX = muzzleX;
        this.muzzleY = muzzleY;
        this.unitsPerTexel = unitsPerTexel;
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
        batch.draw(r, x - originX, y - originY, originX, originY, r.getRegionWidth() * unitsPerTexel,
                r.getRegionHeight() * unitsPerTexel, scale, scale, spins ? angleDeg + spinOffsetDeg : 0f);
    }

    /** True if the renderer measured where this head's barrel ends. */
    public boolean hasMuzzle() {
        return muzzleX != 0 || muzzleY != 0;
    }

    /**
     * Where the barrel ends when the head faces {@code angleDeg}, relative to the head's origin (y up). The
     * barrel turns in the ground plane, so the tilted camera shortens its up/down part by {@code tiltCos}.
     */
    public void muzzle(float angleDeg, float tiltCos, Vector2 out) {
        float rad = angleDeg * MathUtils.degreesToRadians;
        out.set(MathUtils.cos(rad) * muzzleX,
                MathUtils.sin(rad) * muzzleX * tiltCos + muzzleY);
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

    /** Width in game units. */
    public float width() {
        return frames[0].getRegionWidth() * unitsPerTexel;
    }

    /** Height in game units. */
    public float height() {
        return frames[0].getRegionHeight() * unitsPerTexel;
    }
}
