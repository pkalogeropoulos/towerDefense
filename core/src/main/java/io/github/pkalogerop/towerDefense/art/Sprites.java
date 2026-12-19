package io.github.pkalogerop.towerDefense.art;

import com.badlogic.gdx.graphics.g2d.TextureAtlas;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.GdxRuntimeException;
import java.util.HashMap;
import java.util.Map;

/**
 * Finds the {@link Sprite} for a name used in the data files (towers.json, enemies.json).
 *
 * <p>A name the {@link SpriteManifest} knows is a 3D-rendered sprite ({@code r3d/<name>} in the atlas, with
 * its origin, frames and tilt from the manifest); any other name is a plain atlas image (effects, the Fear and
 * Tesla orbs, the Snare net: see tools.effects), drawn centred and rotated. Tower bodies come in one sprite per level: {@code <base>_1}, {@code <base>_2}, ...
 *
 * <p>Sprites are built once and cached: looking up atlas regions searches a list, too slow for every frame.
 */
public final class Sprites {

    /** Flat (2D) images point up; angle 0 is right. */
    private static final float FLAT_SPRITE_OFFSET_DEG = -90f;
    /**
     * Pixels per game unit of the plain atlas images (effects, orbs, the net: {@code gradlew drawEffects ... 2}):
     * twice the detail they are drawn with, like the rendered sprites, so they stay sharp on big screens.
     */
    public static final int FLAT_TEXELS_PER_UNIT = 2;

    private final TextureAtlas atlas;
    private final SpriteManifest manifest;
    private final Map<String, Sprite> cache = new HashMap<>();

    public Sprites(TextureAtlas atlas, SpriteManifest manifest) {
        this.atlas = atlas;
        this.manifest = manifest;
    }

    /** The sprite of that name; throws with a helpful message if it doesn't exist. */
    public Sprite get(String name) {
        Sprite s = cache.get(name);
        if (s == null) {
            s = build(name);
            cache.put(name, s);
        }
        return s;
    }

    /** The tower body for a 1-based level, e.g. "gun_body" level 2 = "gun_body_2" (or "gun_body" if not per level). */
    public Sprite towerBody(String base, int level) {
        return get(bodyName(manifest, base, level));
    }

    /** The shadow drawn on the ground under a flyer ({@code <name>_shadow}), or null if it has none. */
    public Sprite shadowOf(String name) {
        String shadow = name + "_shadow";
        return manifest.has(shadow) ? get(shadow) : null;
    }

    /** Name of the body sprite for a level: {@code <base>_<level>} if rendered per level, else {@code base}. */
    public static String bodyName(SpriteManifest manifest, String base, int level) {
        String perLevel = base + "_" + level;
        return manifest.has(perLevel) ? perLevel : base;
    }

    private Sprite build(String name) {
        SpriteManifest.Entry e = manifest.get(name);
        if (e == null) {
            TextureRegion region = find(name);
            if (region == null) throw missing(name);
            float unit = 1f / FLAT_TEXELS_PER_UNIT;
            return new Sprite(new TextureRegion[] {region}, region.getRegionWidth() * unit / 2f,
                    region.getRegionHeight() * unit / 2f, 0, true, FLAT_SPRITE_OFFSET_DEG, 0, 0, unit);
        }
        String region = SpriteManifest.ATLAS_PREFIX + name;
        TextureRegion[] frames;
        if (e.frames() > 1) {
            Array<TextureAtlas.AtlasRegion> found = atlas.findRegions(region); // sorted by frame index
            if (found.size != e.frames()) {
                throw new GdxRuntimeException("Atlas has " + found.size + " frames of '" + region + "', manifest says "
                        + e.frames() + ": run gradlew renderSprites packTextures");
            }
            frames = new TextureRegion[found.size];
            for (int i = 0; i < found.size; i++) frames[i] = found.get(i);
        } else {
            TextureRegion r = find(region);
            if (r == null) throw missing(region);
            frames = new TextureRegion[] {r};
        }
        // Seen straight down and a single image (projectiles): rotating it is fine. Tilted: never rotate.
        boolean spins = e.frames() == 1 && e.pitch() == 0;
        return new Sprite(frames, e.originX(), e.originY(), e.top(), spins, 0f, e.muzzleX(), e.muzzleY(),
                1f / e.texelsPerUnit());
    }

    /**
     * The atlas region for a file name. The packer reads a trailing "_<number>" as a frame index, so
     * "gun_body_2" is stored as region "gun_body" with index 2: look it up that way too.
     */
    private TextureRegion find(String name) {
        TextureRegion r = atlas.findRegion(name);
        if (r != null) return r;
        int cut = name.lastIndexOf('_');
        if (cut > 0 && cut < name.length() - 1 && name.substring(cut + 1).chars().allMatch(Character::isDigit)) {
            return atlas.findRegion(name.substring(0, cut), Integer.parseInt(name.substring(cut + 1)));
        }
        return null;
    }

    private static GdxRuntimeException missing(String name) {
        return new GdxRuntimeException("The atlas has no sprite '" + name
                + "' (add it to assets-raw/sprites or assets-src/render.json, then run gradlew packTextures)");
    }
}
