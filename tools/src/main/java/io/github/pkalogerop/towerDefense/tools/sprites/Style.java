package io.github.pkalogerop.towerDefense.tools.sprites;

import com.badlogic.gdx.utils.JsonValue;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Everything that makes the rendered sprites look like OUR game, in one place (a "styles" entry in
 * assets-src/render.json). Change a number, run {@code gradlew renderSprites}, and every sprite follows.
 *
 * @param pitchDeg        camera tilt: 0 = straight down (flat map look), 30-45 = "3/4 view" that shows walls
 * @param light           direction TOWARDS the light (x right/east, y up, z down the screen/south); fixed
 *                        in the world, so a rotated turret keeps its light from the same side
 * @param bands           cel shading: light levels (0..1 of n.l) where the shade steps up, e.g. [0.3, 0.7]
 * @param bandLight       brightness of each step, one more entry than {@code bands}, e.g. [0.6, 0.82, 1]
 * @param shadeTint       colour the darker steps lean towards (cool shadows look less muddy than black)
 * @param shadeTintAmount how much the darkest step leans to {@code shadeTint} (0 = plain darkening)
 * @param creaseDeg       draw a line where two faces meet at more than this angle (0 = no crease lines)
 * @param lineDarken      crease/overlap lines are the surface colour times this (0 = black)
 * @param lineWidth       width of those lines, in final pixels
 * @param outlineWidth    silhouette outline width in final pixels (0 = none)
 * @param outlineColor    silhouette colour, ARGB
 * @param shadowOffsetX   drop shadow offset in final pixels (+x right, +y down)
 * @param shadowAlpha     drop shadow opacity (0 = none)
 * @param shadowBlur      drop shadow softness in final pixels
 * @param swatches        palette: "column,row" swatch in the colormap to new colour, see {@link Colormap}
 * @param materials       palette for flat-coloured kits: material name to new colour
 * @param supersample     each final pixel is the average of supersample^2 rendered ones (smooth edges)
 * @param pixelsPerUnit   final pixels per model unit; 64 = one tile, like our map
 */
public record Style(float pitchDeg, float[] light, float[] bands, float[] bandLight, int shadeTint,
                    float shadeTintAmount, float creaseDeg, float lineDarken, float lineWidth,
                    float outlineWidth, int outlineColor, float shadowOffsetX, float shadowOffsetY,
                    float shadowAlpha, float shadowBlur, Map<String, Integer> swatches,
                    Map<String, Integer> materials, float hueShift,
                    float saturation, float brightness, int supersample, float pixelsPerUnit) {

    /** Plain defaults; every field can be overridden per style. */
    public static final Style DEFAULT = new Style(0, new float[] {-0.5f, 1f, -0.45f}, new float[] {0.35f, 0.75f},
            new float[] {0.62f, 0.83f, 1f}, 0x2A3A6B, 0.25f, 50, 0.5f, 1f, 1.5f, 0xFF1E1A2E, 3, 4, 0.3f, 2,
            Map.of(), Map.of(), 0, 1, 1, 4, 64);

    /** Reads a style from JSON; missing fields keep the value from {@code base}. */
    public static Style fromJson(JsonValue json, Style base) {
        Map<String, Integer> swatches = colors(json.get("swatches"), base.swatches);
        Map<String, Integer> materials = colors(json.get("materials"), base.materials);
        float[] shadowOffset = floats(json, "shadowOffset", new float[] {base.shadowOffsetX, base.shadowOffsetY});
        Style s = new Style(
                json.getFloat("pitchDeg", base.pitchDeg),
                floats(json, "light", base.light),
                floats(json, "bands", base.bands),
                floats(json, "bandLight", base.bandLight),
                json.has("shadeTint") ? parseColor(json.getString("shadeTint")) & 0xFFFFFF : base.shadeTint,
                json.getFloat("shadeTintAmount", base.shadeTintAmount),
                json.getFloat("creaseDeg", base.creaseDeg),
                json.getFloat("lineDarken", base.lineDarken),
                json.getFloat("lineWidth", base.lineWidth),
                json.getFloat("outlineWidth", base.outlineWidth),
                json.has("outlineColor") ? parseColor(json.getString("outlineColor")) : base.outlineColor,
                shadowOffset[0], shadowOffset[1],
                json.getFloat("shadowAlpha", base.shadowAlpha),
                json.getFloat("shadowBlur", base.shadowBlur),
                swatches, materials,
                json.getFloat("hueShift", base.hueShift),
                json.getFloat("saturation", base.saturation),
                json.getFloat("brightness", base.brightness),
                json.getInt("supersample", base.supersample),
                json.getFloat("pixelsPerUnit", base.pixelsPerUnit));
        if (s.bandLight.length != s.bands.length + 1) {
            throw new IllegalArgumentException("bandLight needs one more entry than bands (" + s.bands.length + ")");
        }
        return s;
    }

    /** The same style seen from another camera tilt (ground tiles are always rendered straight down). */
    public Style withPitch(float pitch) {
        return new Style(pitch, light, bands, bandLight, shadeTint, shadeTintAmount, creaseDeg, lineDarken,
                lineWidth, outlineWidth, outlineColor, shadowOffsetX, shadowOffsetY, shadowAlpha, shadowBlur,
                swatches, materials, hueShift, saturation, brightness, supersample, pixelsPerUnit);
    }

    /**
     * The same look at {@code k} times the resolution: k times more pixels per unit, and outlines, lines and
     * shadows k times thicker, so a sprite rendered with it is the same picture, only sharper.
     */
    public Style scaledBy(float k) {
        if (k == 1) return this;
        return new Style(pitchDeg, light, bands, bandLight, shadeTint, shadeTintAmount, creaseDeg, lineDarken,
                lineWidth * k, outlineWidth * k, outlineColor, shadowOffsetX * k, shadowOffsetY * k, shadowAlpha,
                shadowBlur * k, swatches, materials, hueShift, saturation, brightness, supersample, pixelsPerUnit * k);
    }

    /** The same style with some colours replaced (a sprite's own accent, e.g. an icy Frost tower). */
    public Style withColors(JsonValue spriteSwatches, JsonValue spriteMaterials) {
        if (spriteSwatches == null && spriteMaterials == null) return this;
        return new Style(pitchDeg, light, bands, bandLight, shadeTint, shadeTintAmount, creaseDeg, lineDarken,
                lineWidth, outlineWidth, outlineColor, shadowOffsetX, shadowOffsetY, shadowAlpha, shadowBlur,
                colors(spriteSwatches, swatches), colors(spriteMaterials, materials), hueShift, saturation,
                brightness, supersample, pixelsPerUnit);
    }

    /** {@code base} plus the "name": "#colour" entries of {@code json} (if any). */
    private static Map<String, Integer> colors(JsonValue json, Map<String, Integer> base) {
        Map<String, Integer> out = new LinkedHashMap<>(base);
        if (json != null) {
            for (JsonValue e = json.child; e != null; e = e.next) out.put(e.name, parseColor(e.asString()));
        }
        return out;
    }

    private static float[] floats(JsonValue json, String name, float[] fallback) {
        return json.has(name) ? json.get(name).asFloatArray() : fallback;
    }

    /** "#rrggbb" (opaque) or "#aarrggbb" to ARGB. */
    static int parseColor(String s) {
        String hex = s.startsWith("#") ? s.substring(1) : s;
        long v = Long.parseLong(hex, 16);
        if (hex.length() == 6) return (int) (0xFF000000L | v);
        if (hex.length() == 8) return (int) v;
        throw new IllegalArgumentException("Colour must be #rrggbb or #aarrggbb: " + s);
    }
}
