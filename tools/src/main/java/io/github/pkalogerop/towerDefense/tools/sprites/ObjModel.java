package io.github.pkalogerop.towerDefense.tools.sprites;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * A triangle mesh read from a Wavefront OBJ file (the plain-text 3D format every modelling tool exports).
 *
 * <p>Only what Kenney-style low-poly models use is supported: vertex positions ({@code v}), texture
 * coordinates ({@code vt}), faces ({@code f}, polygons are split into triangles) and materials
 * ({@code usemtl} + the {@code .mtl} file's {@code Kd} colour or {@code map_Kd} texture). Normals in the file are
 * ignored: the renderer uses each triangle's own (flat) normal, which is what gives the faceted low-poly look.
 * Kits colour models in one of two ways: texture coordinates into a "colormap" palette image (see
 * {@link Colormap}; e.g. the Tower Defense Kit), or one flat colour per named material (e.g. the Space Kit).
 *
 * <p>Coordinates: Y is up; 1 unit = 1 map tile.
 */
public final class ObjModel {

    /** One triangle: 3 corners (x, y, z), their texture coordinates (u, v), and its material name. */
    public record Triangle(float[] x, float[] y, float[] z, float[] u, float[] v, String material) {
    }

    /** A material from the .mtl file: its flat colour, and whether it reads a texture (the colormap) instead. */
    public record Material(int color, boolean textured) {
    }

    private final List<Triangle> triangles;
    private final Map<String, Material> materials;

    public ObjModel(List<Triangle> triangles) {
        this(triangles, Map.of());
    }

    public ObjModel(List<Triangle> triangles, Map<String, Material> materials) {
        this.triangles = List.copyOf(triangles);
        this.materials = Map.copyOf(materials);
    }

    /** The material of that name; unknown names count as textured (the colormap kits' default). */
    public Material material(String name) {
        Material m = name == null ? null : materials.get(name);
        return m != null ? m : new Material(0xFFFFFF, true);
    }

    public List<Triangle> triangles() {
        return triangles;
    }

    /** Loads the OBJ file and the .mtl material file(s) it names. */
    public static ObjModel load(Path file) throws IOException {
        List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);
        Map<String, Material> materials = new HashMap<>();
        for (String line : lines) {
            if (line.startsWith("mtllib ")) {
                Path mtl = file.resolveSibling(line.substring(7).strip());
                if (Files.exists(mtl)) materials.putAll(parseMaterials(Files.readAllLines(mtl, StandardCharsets.UTF_8)));
            }
        }
        return new ObjModel(parse(lines).triangles, materials);
    }

    /** Reads {@code newmtl} names with their {@code Kd} (diffuse colour, 0..1) and {@code map_Kd} (texture). */
    public static Map<String, Material> parseMaterials(List<String> lines) {
        Map<String, Material> materials = new HashMap<>();
        String name = null;
        int color = 0xFFFFFF;
        boolean textured = false;
        for (String raw : lines) {
            String[] parts = raw.strip().split("\\s+");
            switch (parts[0]) {
                case "newmtl" -> {
                    if (name != null) materials.put(name, new Material(color, textured));
                    name = parts.length > 1 ? parts[1] : "";
                    color = 0xFFFFFF;
                    textured = false;
                }
                case "Kd" -> color = Colormap.rgb(num(parts[1]) * 255, num(parts[2]) * 255, num(parts[3]) * 255);
                case "map_Kd" -> textured = true;
                default -> {
                }
            }
        }
        if (name != null) materials.put(name, new Material(color, textured));
        return materials;
    }

    /** Parses OBJ text, one line per list entry. */
    public static ObjModel parse(List<String> lines) {
        List<float[]> positions = new ArrayList<>();
        List<float[]> uvs = new ArrayList<>();
        List<Triangle> triangles = new ArrayList<>();
        String material = null;
        for (String raw : lines) {
            String line = raw.strip();
            if (line.isEmpty() || line.startsWith("#")) continue;
            String[] parts = line.split("\\s+");
            switch (parts[0]) {
                case "v" -> positions.add(new float[] {num(parts[1]), num(parts[2]), num(parts[3])});
                case "vt" -> uvs.add(new float[] {num(parts[1]), parts.length > 2 ? num(parts[2]) : 0});
                case "f" -> {
                    int corners = parts.length - 1;
                    int[] p = new int[corners];
                    int[] t = new int[corners];
                    for (int i = 0; i < corners; i++) {
                        String[] idx = parts[i + 1].split("/");
                        p[i] = index(idx[0], positions.size());
                        t[i] = idx.length > 1 && !idx[1].isEmpty() ? index(idx[1], uvs.size()) : -1;
                    }
                    // A polygon with n corners becomes n-2 triangles sharing corner 0 (a "fan").
                    for (int i = 1; i + 1 < corners; i++) {
                        triangles.add(triangle(positions, uvs, new int[] {p[0], p[i], p[i + 1]},
                                new int[] {t[0], t[i], t[i + 1]}, material));
                    }
                }
                case "usemtl" -> material = parts.length > 1 ? parts[1] : null;
                default -> {
                    // g, o, s, mtllib, vn: not needed here (flat normals; mtllib is read by load())
                }
            }
        }
        return new ObjModel(triangles);
    }

    private static Triangle triangle(List<float[]> positions, List<float[]> uvs, int[] p, int[] t, String material) {
        float[] x = new float[3], y = new float[3], z = new float[3], u = new float[3], v = new float[3];
        for (int i = 0; i < 3; i++) {
            float[] pos = positions.get(p[i]);
            x[i] = pos[0];
            y[i] = pos[1];
            z[i] = pos[2];
            if (t[i] >= 0) {
                u[i] = uvs.get(t[i])[0];
                v[i] = uvs.get(t[i])[1];
            }
        }
        return new Triangle(x, y, z, u, v, material);
    }

    /** OBJ indices start at 1; negative ones count back from the last entry so far. */
    private static int index(String s, int count) {
        int i = Integer.parseInt(s);
        return i < 0 ? count + i : i - 1;
    }

    private static float num(String s) {
        return Float.parseFloat(s);
    }

    /** Lowest and highest X and Z: {minX, maxX, minZ, maxZ}. */
    public float[] footprint() {
        float[] b = {Float.MAX_VALUE, -Float.MAX_VALUE, Float.MAX_VALUE, -Float.MAX_VALUE};
        for (Triangle t : triangles) {
            for (int i = 0; i < 3; i++) {
                b[0] = Math.min(b[0], t.x()[i]);
                b[1] = Math.max(b[1], t.x()[i]);
                b[2] = Math.min(b[2], t.z()[i]);
                b[3] = Math.max(b[3], t.z()[i]);
            }
        }
        return b;
    }

    /** Highest Y of the model: where the next stacked part starts. */
    public float top() {
        float top = Float.NEGATIVE_INFINITY;
        for (Triangle t : triangles) {
            for (float y : t.y()) top = Math.max(top, y);
        }
        return triangles.isEmpty() ? 0 : top;
    }
}
