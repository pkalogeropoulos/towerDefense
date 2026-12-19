package io.github.pkalogerop.towerDefense.tools.sprites;

import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import javax.imageio.ImageIO;

/**
 * Renders 3D models into the game's 2D sprites, following a job file (assets-src/render.json).
 *
 * <p>Why: free 3D kits (CC0) plus our own renderer give art in a style no other game has. The models are raw
 * material; camera, light, palette, lines and shadows come from our {@link Style}, so models from different
 * kits come out matching, and a style change re-renders every sprite.
 *
 * <p>The job file lists:
 * <ul>
 *   <li>{@code kits}: named model folders (OBJ), each with an optional {@code colormap} palette image. A part
 *       names its model as {@code "kit:model"}; without a kit name the first kit is used;</li>
 *   <li>{@code styles}: named {@link Style}s; one may build on another with {@code "base": "name"};
 *       {@code style} picks the one used;</li>
 *   <li>{@code stacks}: named part lists, used in a sprite's parts as {@code "@name"} (shared tower bodies);</li>
 *   <li>{@code palettes}: named colour accents ({@code swatches} / {@code materials}), used by a sprite's
 *       {@code palette} (e.g. one "alien" look for every enemy, one accent colour per tower);</li>
 *   <li>{@code sprites}: what to render (see {@link #render}).</li>
 *   <li>{@code output}: the folder for the PNGs (emptied of old PNGs first), and {@code manifest}: a JSON file
 *       telling the game each sprite's size, origin, frame count and stack height;</li>
 *   <li>{@code tileset}: the map tileset built from the kit's ground tiles, see {@link TilesetBuilder};</li>
 *   <li>{@code resolution}: texels per game unit (default 1). At 2 every image has twice the pixels it is
 *       drawn with, so it stays sharp when the 1280 x 720 game is shown on a 1080p or 1440p screen; the game
 *       scales it down (with mipmaps) on small windows.</li>
 * </ul>
 *
 * <p>A sprite has a {@code name} (the PNG name), {@code parts} (stacked bottom to top), {@code size} [w, h] in
 * pixels, {@code anchor} [x, y] (the pixel, from the bottom-left, where the model's ground origin goes;
 * default: the image centre), {@code yaw} (degrees to turn the model so it faces right), {@code rotations}
 * (render that many angles, counter-clockwise, as name_00, name_01, ...: the atlas then holds them as one
 * animation-style list), {@code outline} / {@code shadow} (default true), {@code shadowOnly} (just the soft
 * shadow, for things that fly), {@code muzzle} (turret heads: {@code true} measures where the barrel ends,
 * {@code {"minY": n}} measures ignoring the lowest n pixels, {@code [x, y]} sets it by hand; written to the
 * manifest as {@code muzzleX} / {@code muzzleY}), {@code pitchDeg} (another camera tilt; ground tiles use 0 so they join
 * seamlessly on our flat grid), {@code palette} and {@code swatches} / {@code materials} (colour accents),
 * {@code scale} (the whole sprite: every part and the stacking) and {@code tilt} (tip the whole stack forward:
 * 90 lays it on its side, top pointing the way the sprite faces).
 *
 * <p>A part is a model name, or an object: {@code model}, {@code ghost} (takes up height, not drawn),
 * {@code y} (height to place it at; default: on top of the previous part), {@code scale}, {@code yaw},
 * {@code offset} [x, z] and {@code center} (move the model's footprint centre to its origin).
 *
 * <p>Command line: {@code [job.json] [--out folder] [--style name] [--all-styles]}. With
 * {@code --all-styles} every style is rendered into its own sub-folder, to compare them (no manifest).
 */
public final class SpriteRenderer {

    private record Kit(Path dir, BufferedImage colormap) {
    }

    private final Map<String, Kit> kits = new LinkedHashMap<>();
    private final String defaultKit;
    private final Map<String, Style> styles;
    private final Map<String, JsonValue> stacks = new HashMap<>();
    private final Map<String, JsonValue> palettes = new HashMap<>();
    private final List<JsonValue> sprites = new ArrayList<>();
    private final Map<String, ObjModel> models = new HashMap<>();
    private final Map<String, Colormap> colormaps = new HashMap<>();
    private final String defaultStyle;
    private final Path defaultOut;
    private final Path manifest;
    private final Path root;
    private final JsonValue tileset;
    /** Texels per game unit: 2 = every image has twice the pixels it is drawn with (sharp on big screens). */
    private final int resolution;

    public SpriteRenderer(Path jobFile) throws IOException {
        this(new JsonReader().parse(Files.readString(jobFile)), jobFile.toAbsolutePath().getParent().getParent());
    }

    /** @param root the folder that paths in the job are relative to (the project folder) */
    public SpriteRenderer(JsonValue job, Path root) throws IOException {
        for (JsonValue k = job.get("kits").child; k != null; k = k.next) {
            Path dir = root.resolve(k.getString("models"));
            BufferedImage colormap = k.has("colormap") ? ImageIO.read(dir.resolve(k.getString("colormap")).toFile())
                    : new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB);
            kits.put(k.name, new Kit(dir, colormap));
        }
        defaultKit = kits.keySet().iterator().next();
        styles = readStyles(job.get("styles"));
        defaultStyle = job.getString("style");
        defaultOut = root.resolve(job.getString("output"));
        manifest = job.has("manifest") ? root.resolve(job.getString("manifest")) : null;
        this.root = root;
        tileset = job.get("tileset");
        resolution = job.getInt("resolution", 1);
        if (job.has("stacks")) {
            for (JsonValue s = job.get("stacks").child; s != null; s = s.next) stacks.put(s.name, s);
        }
        if (job.has("palettes")) {
            for (JsonValue s = job.get("palettes").child; s != null; s = s.next) palettes.put(s.name, s);
        }
        for (JsonValue s = job.get("sprites").child; s != null; s = s.next) sprites.add(s);
        if (!styles.containsKey(defaultStyle)) throw new IllegalArgumentException("Unknown style " + defaultStyle);
    }

    /** Styles in file order; "base" must name a style defined above it. */
    static Map<String, Style> readStyles(JsonValue json) {
        Map<String, Style> styles = new LinkedHashMap<>();
        for (JsonValue s = json.child; s != null; s = s.next) {
            Style base = Style.DEFAULT;
            if (s.has("base")) {
                base = styles.get(s.getString("base"));
                if (base == null) throw new IllegalArgumentException(s.name + ": base style must come first");
            }
            styles.put(s.name, Style.fromJson(s, base));
        }
        return styles;
    }

    public Map<String, Style> styles() {
        return styles;
    }

    /** Texels per game unit of every rendered image. */
    public int resolution() {
        return resolution;
    }

    /**
     * Renders every sprite of the job with {@code style} into {@code outDir} (after deleting the PNGs already
     * there, so renamed sprites leave nothing behind); returns the manifest JSON.
     */
    public String renderAll(Style style, Path outDir) throws IOException {
        Files.createDirectories(outDir);
        try (DirectoryStream<Path> old = Files.newDirectoryStream(outDir, "*.png")) {
            for (Path p : old) Files.delete(p);
        }
        StringBuilder json = new StringBuilder("{\n");
        for (JsonValue sprite : sprites) {
            String name = sprite.getString("name");
            int rotations = sprite.getInt("rotations", 0);
            Rendered first = null;
            for (int i = 0; i < Math.max(1, rotations); i++) {
                Rendered r = render(sprite, style, rotations <= 0 ? 0 : 360f * i / rotations);
                String file = rotations <= 0 ? name : String.format("%s_%02d", name, i);
                ImageIO.write(r.image, "png", outDir.resolve(file + ".png").toFile());
                if (first == null) first = r;
            }
            if (json.length() > 2) json.append(",\n");
            // Everything in the manifest is in game units (one tile = 64), whatever the image resolution.
            json.append(String.format(Locale.ROOT,
                    "  \"%s\": { \"width\": %d, \"height\": %d, \"originX\": %.1f, \"originY\": %.1f, \"frames\": %d, \"top\": %.1f, \"pitch\": %.1f, \"texelsPerUnit\": %d",
                    name, first.image.getWidth() / resolution, first.image.getHeight() / resolution, first.originX,
                    first.originY, Math.max(1, rotations), first.top, first.pitch, resolution));
            JsonValue muzzleSpec = sprite.get("muzzle");
            if (muzzleSpec != null && !(muzzleSpec.isBoolean() && !muzzleSpec.asBoolean())) {
                float[] m;
                if (muzzleSpec.isArray()) {
                    m = muzzleSpec.asFloatArray(); // set by hand (a head with no barrel), in game units
                } else { // measured on the image, in its texels, then back to game units
                    float minY = muzzleSpec.isObject() ? muzzleSpec.getFloat("minY", Float.NEGATIVE_INFINITY) : Float.NEGATIVE_INFINITY;
                    m = muzzle(first.image, first.originX * resolution, first.originY * resolution, minY * resolution);
                    m[0] /= resolution;
                    m[1] /= resolution;
                }
                json.append(String.format(Locale.ROOT, ", \"muzzleX\": %.1f, \"muzzleY\": %.1f", m[0], m[1]));
            }
            json.append(" }");
        }
        return json.append("\n}\n").toString();
    }

    /**
     * Where the barrel ends on a turret head facing right (frame 0), relative to its origin: {x, y} in pixels,
     * y up. Measured, not configured: the rightmost solid pixel column is the muzzle, at the middle of its solid
     * pixels. Pixels lower than {@code minY} above the origin are ignored (a base plate wider than the barrel).
     * The game turns this point with the head, so shots and flashes start at the barrel's end.
     */
    static float[] muzzle(BufferedImage head, float originX, float originY, float minY) {
        int lowestRow = Float.isInfinite(minY) ? head.getHeight() - 1 : (int) Math.floor(head.getHeight() - 1 - originY - minY);
        for (int x = head.getWidth() - 1; x >= 0; x--) {
            int top = -1, bottom = -1;
            for (int y = 0; y <= Math.min(lowestRow, head.getHeight() - 1); y++) {
                if ((head.getRGB(x, y) >>> 24) < 128) continue;
                if (top < 0) top = y;
                bottom = y;
            }
            if (top >= 0) {
                float middleFromBottom = head.getHeight() - 1 - (top + bottom) / 2f;
                return new float[] {x + 0.5f - originX, middleFromBottom - originY};
            }
        }
        return new float[] {0, 0};
    }

    /**
     * One rendered image, with its origin (the pixel, from the bottom-left, where the ground point under the
     * model is), its top (how many pixels above the origin the top of the stack appears: where a turret
     * head sits on this tower) and the camera tilt it was seen from (0 = straight down: the game may spin
     * such a sprite freely; tilted ones must use their pre-rendered angles instead).
     */
    public record Rendered(BufferedImage image, float originX, float originY, float top, float pitch) {
    }

    /**
     * One sprite, turned {@code angleDeg} counter-clockwise from facing right. Sizes in the job are in game units;
     * the image has {@code resolution} times as many pixels. The returned origin and top are in game units.
     */
    public Rendered render(JsonValue sprite, Style style, float angleDeg) throws IOException {
        int[] size = sprite.has("size") ? sprite.get("size").asIntArray() : new int[] {64, 64};
        float[] anchor = sprite.has("anchor") ? sprite.get("anchor").asFloatArray()
                : new float[] {size[0] / 2f, size[1] / 2f};
        int k = resolution;
        Style view = style;
        if (sprite.has("palette")) {
            JsonValue palette = palettes.get(sprite.getString("palette"));
            if (palette == null) throw new IllegalArgumentException("Unknown palette " + sprite.getString("palette"));
            view = view.withColors(palette.get("swatches"), palette.get("materials"));
        }
        view = view.withColors(sprite.get("swatches"), sprite.get("materials"));
        float spriteScale = sprite.getFloat("scale", 1);
        float tilt = sprite.getFloat("tilt", 0);
        if (sprite.has("pitchDeg")) view = view.withPitch(sprite.getFloat("pitchDeg"));
        Style colors = view;
        Colormap colormapFor = null;
        List<Rasterizer.Part> parts = new ArrayList<>();
        float y = 0;
        for (JsonValue p : expand(sprite.get("parts"))) {
            String modelName = p.isString() ? p.asString() : p.getString("model");
            String kitName = modelName.contains(":") ? modelName.substring(0, modelName.indexOf(':')) : defaultKit;
            Kit kit = kits.get(kitName);
            if (kit == null) throw new IllegalArgumentException(sprite.getString("name") + ": unknown kit " + kitName);
            ObjModel model = model(kit, modelName.substring(modelName.indexOf(':') + 1));
            Colormap colormap = colormaps.computeIfAbsent(kitName + "|" + colors.swatches() + colors.hueShift()
                            + "|" + colors.saturation() + "|" + colors.brightness(),
                    key -> Colormap.recoloured(kit.colormap(), colors.swatches(), colors.hueShift(),
                            colors.saturation(), colors.brightness()));
            float scale = spriteScale, yaw = 0, cx = 0, cz = 0;
            float[] offset = {0, 0};
            boolean ghost = false;
            float partY = y;
            if (!p.isString()) {
                scale = p.getFloat("scale", 1) * spriteScale;
                yaw = p.getFloat("yaw", 0);
                if (p.has("offset")) offset = p.get("offset").asFloatArray();
                ghost = p.getBoolean("ghost", false);
                partY = p.has("y") ? p.getFloat("y") * spriteScale : y;
                if (p.getBoolean("center", false)) {
                    float[] b = model.footprint();
                    cx = (b[0] + b[1]) / 2;
                    cz = (b[2] + b[3]) / 2;
                }
            }
            if (!ghost) {
                parts.add(new Rasterizer.Part(model, partY, colormap, colors.materials(), scale, yaw,
                        offset[0], offset[1], cx, cz, tilt));
            }
            y = partY + model.top() * scale;
        }
        float yaw = sprite.getFloat("yaw", 0) + angleDeg;
        Style hd = view.scaledBy(k);
        Rasterizer.Frame frame = Rasterizer.render(parts, yaw, hd, size[0] * k, size[1] * k, anchor[0] * k, anchor[1] * k);
        BufferedImage image = sprite.getBoolean("shadowOnly", false)
                ? Finisher.shadowOnly(frame, hd)
                : Finisher.finish(frame, hd, sprite.getBoolean("outline", true), sprite.getBoolean("shadow", true));
        float top = (float) (y * Math.sin(Math.toRadians(view.pitchDeg())) * view.pixelsPerUnit());
        return new Rendered(image, anchor[0], anchor[1], top, view.pitchDeg());
    }

    /** The parts list with "@stack" references replaced by that stack's parts. */
    private List<JsonValue> expand(JsonValue parts) {
        List<JsonValue> out = new ArrayList<>();
        for (JsonValue p = parts.child; p != null; p = p.next) {
            if (p.isString() && p.asString().startsWith("@")) {
                JsonValue stack = stacks.get(p.asString().substring(1));
                if (stack == null) throw new IllegalArgumentException("Unknown stack " + p.asString());
                out.addAll(expand(stack));
            } else {
                out.add(p);
            }
        }
        return out;
    }

    private ObjModel model(Kit kit, String name) throws IOException {
        Path file = kit.dir().resolve(name + ".obj");
        String key = file.toString();
        ObjModel m = models.get(key);
        if (m == null) {
            if (!Files.exists(file)) throw new IOException("No model " + file);
            m = ObjModel.load(file);
            models.put(key, m);
        }
        return m;
    }

    public static void main(String[] args) throws IOException {
        Path job = Path.of("assets-src/render.json");
        Path out = null;
        String styleName = null;
        boolean allStyles = false;
        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "--out" -> out = Path.of(args[++i]);
                case "--style" -> styleName = args[++i];
                case "--all-styles" -> allStyles = true;
                default -> job = Path.of(args[i]);
            }
        }
        SpriteRenderer renderer = new SpriteRenderer(job);
        Path outDir = out != null ? out : renderer.defaultOut;
        long start = System.currentTimeMillis();
        if (allStyles) {
            for (Map.Entry<String, Style> e : renderer.styles.entrySet()) {
                renderer.renderAll(e.getValue(), outDir.resolve(e.getKey()));
                System.out.printf("Style %-10s -> %s%n", e.getKey(), outDir.resolve(e.getKey()));
            }
        } else {
            String name = styleName != null ? styleName : renderer.defaultStyle;
            Style style = renderer.styles.get(name);
            if (style == null) throw new IllegalArgumentException("Unknown style " + name);
            String manifestJson = renderer.renderAll(style, outDir);
            if (renderer.manifest != null && out == null) {
                Files.createDirectories(renderer.manifest.getParent());
                Files.writeString(renderer.manifest, manifestJson, StandardCharsets.UTF_8);
            }
            System.out.printf("Style %s: %d sprites -> %s%n", name, renderer.sprites.size(), outDir);
            if (renderer.tileset != null && out == null) {
                int tiles = TilesetBuilder.build(renderer, style, renderer.tileset, renderer.root);
                System.out.printf("Tileset: %d tiles -> %s%n", tiles, renderer.tileset.getString("tsx"));
            }
        }
        System.out.printf("Done in %.1f s%n", (System.currentTimeMillis() - start) / 1000f);
    }
}
