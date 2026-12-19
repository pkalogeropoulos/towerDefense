package io.github.pkalogerop.towerDefense.effects;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.math.Interpolation;
import java.util.ArrayList;
import java.util.List;
import io.github.pkalogerop.towerDefense.art.Sprites;

/**
 * Short-lived, purely visual sprites: muzzle flashes, sparks, scorch marks.
 *
 * <p>Each effect is "fire and forget": it animates its scale and transparency from a start to an end value
 * over its duration, then removes itself. Effects never influence the game, which is why they live in the
 * view and not in the world.
 */
public class Effects {

    /** Effect images have twice the detail they are drawn with (sharp on big screens), see {@link Sprites}. */
    private static final float UNITS_PER_TEXEL = 1f / Sprites.FLAT_TEXELS_PER_UNIT;

    /** One animated sprite. Mutable only through {@link #age}; everything else is fixed at creation. */
    private static final class Effect {
        final TextureRegion region;
        final float x, y, originX, originY, rotation, duration;
        final float scaleFrom, scaleTo, alphaFrom, alphaTo;
        float age;

        Effect(TextureRegion region, float x, float y, float originX, float originY, float rotation,
               float duration, float scaleFrom, float scaleTo, float alphaFrom, float alphaTo) {
            this.region = region;
            this.x = x;
            this.y = y;
            this.originX = originX;
            this.originY = originY;
            this.rotation = rotation;
            this.duration = duration;
            this.scaleFrom = scaleFrom;
            this.scaleTo = scaleTo;
            this.alphaFrom = alphaFrom;
            this.alphaTo = alphaTo;
        }
    }

    private final List<Effect> effects = new ArrayList<>();

    /**
     * Adds an effect.
     *
     * @param x,y        world position of the region's origin point
     * @param originX,originY pivot inside the region, in its pixels (for placement, rotation and scaling)
     * @param rotation   degrees
     * @param duration   seconds until it disappears
     */
    public void add(TextureRegion region, float x, float y, float originX, float originY, float rotation,
                    float duration, float scaleFrom, float scaleTo, float alphaFrom, float alphaTo) {
        effects.add(new Effect(region, x, y, originX, originY, rotation, duration, scaleFrom, scaleTo, alphaFrom, alphaTo));
    }

    /** Same, with the pivot in the middle of the region. */
    public void addCentered(TextureRegion region, float x, float y, float rotation, float duration,
                            float scaleFrom, float scaleTo, float alphaFrom, float alphaTo) {
        add(region, x, y, region.getRegionWidth() / 2f, region.getRegionHeight() / 2f, rotation,
                duration, scaleFrom, scaleTo, alphaFrom, alphaTo);
    }

    public void update(float delta) {
        for (Effect e : effects) e.age += delta;
        effects.removeIf(e -> e.age >= e.duration);
    }

    /** Draws all effects. Must be called between batch.begin() and end(); leaves the batch colour white. */
    public void draw(Batch batch) {
        for (Effect e : effects) {
            float t = Math.min(1f, e.age / e.duration);
            // Interpolation.fade eases in and out: smoother than a straight linear change.
            float alpha = Interpolation.fade.apply(e.alphaFrom, e.alphaTo, t);
            float scale = Interpolation.linear.apply(e.scaleFrom, e.scaleTo, t);
            batch.setColor(1f, 1f, 1f, alpha);
            // The images have FLAT_TEXELS_PER_UNIT pixels per game unit: draw them (and their pivot) that much smaller.
            float ox = e.originX * UNITS_PER_TEXEL, oy = e.originY * UNITS_PER_TEXEL;
            batch.draw(e.region, e.x - ox, e.y - oy, ox, oy, e.region.getRegionWidth() * UNITS_PER_TEXEL,
                    e.region.getRegionHeight() * UNITS_PER_TEXEL, scale, scale, e.rotation);
        }
        batch.setColor(Color.WHITE);
    }

    public void clear() {
        effects.clear();
    }
}
