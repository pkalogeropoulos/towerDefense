package io.github.pkalogerop.towerDefense.art;

import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * What the sprite renderer ({@code gradlew renderSprites}, see tools/) wrote about each 3D-rendered sprite, in
 * data/sprites3d.json. The images themselves are in the atlas as {@code r3d/<name>}.
 *
 * <p>Pure data, no GPU: tests can read it too.
 */
public final class SpriteManifest {

    /** Where the game finds the manifest. */
    public static final String FILE = "data/sprites3d.json";
    /** Atlas folder (region name prefix) of the rendered sprites. */
    public static final String ATLAS_PREFIX = "r3d/";

    /**
     * One sprite.
     *
     * @param width,height image size in pixels
     * @param originX,originY the pixel (from the bottom-left) over the ground point under the model: it is
     *                        drawn so that this pixel lands on the object's map position
     * @param frames how many angles were rendered (1 = a single image)
     * @param top    how far above the origin the top of the model appears: where a tower's head sits
     * @param pitch  camera tilt it was rendered with; 0 = seen straight down
     * @param muzzleX,muzzleY turret heads: where the barrel ends when facing right, in pixels from the origin
     *                        (y up); 0, 0 if not measured
     * @param texelsPerUnit   image pixels per game unit: 2 = the image is twice as detailed as it is drawn
     *                        (all other numbers here are game units, whatever this is)
     */
    public record Entry(int width, int height, float originX, float originY, int frames, float top, float pitch,
                        float muzzleX, float muzzleY, int texelsPerUnit) {
    }

    private final Map<String, Entry> entries;

    private SpriteManifest(Map<String, Entry> entries) {
        this.entries = Collections.unmodifiableMap(entries);
    }

    public static SpriteManifest load(FileHandle file) {
        return parse(file.readString("UTF-8"));
    }

    public static SpriteManifest parse(String json) {
        Map<String, Entry> entries = new LinkedHashMap<>();
        for (JsonValue e = new JsonReader().parse(json).child; e != null; e = e.next) {
            entries.put(e.name, new Entry(e.getInt("width"), e.getInt("height"), e.getFloat("originX"),
                    e.getFloat("originY"), e.getInt("frames", 1), e.getFloat("top", 0), e.getFloat("pitch", 0),
                    e.getFloat("muzzleX", 0), e.getFloat("muzzleY", 0), e.getInt("texelsPerUnit", 1)));
        }
        return new SpriteManifest(entries);
    }

    /** The entry, or null if no sprite of that name was rendered. */
    public Entry get(String name) {
        return entries.get(name);
    }

    public boolean has(String name) {
        return entries.containsKey(name);
    }

    public Map<String, Entry> entries() {
        return entries;
    }

    /**
     * The rendered frame closest to {@code angleDeg} (0 = facing right, counter-clockwise), when the sprite was
     * rendered at {@code frames} evenly spaced angles starting at 0.
     */
    public static int frameIndex(float angleDeg, int frames) {
        if (frames <= 1) return 0;
        float step = 360f / frames;
        int i = Math.round(angleDeg / step) % frames;
        return i < 0 ? i + frames : i;
    }
}
