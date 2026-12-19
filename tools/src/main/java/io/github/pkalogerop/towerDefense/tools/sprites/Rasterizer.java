package io.github.pkalogerop.towerDefense.tools.sprites;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

/**
 * A tiny software 3D renderer: draws triangles into a high-resolution {@link Frame} with a depth buffer and
 * cel ("toon") shading. No GPU needed, so it runs anywhere, including in a build or a CI job.
 *
 * <p>The camera is orthographic (no perspective, like every 2D game sprite) and looks down at the model,
 * tilted by {@link Style#pitchDeg()}. The model can be turned around its vertical axis first ({@code yawDeg},
 * counter-clockwise as seen on screen), which is how the 32 angles of a turret are made. The light stays
 * fixed in the world while the model turns.
 */
public final class Rasterizer {

    /**
     * A model placed in the scene.
     *
     * @param y          lifted by this many units (stacked tower parts)
     * @param colormap   colours for textured materials (colormap kits)
     * @param materials  colour overrides for flat-coloured materials, by name (material kits); others keep
     *                   their own colour
     * @param scale      size factor, around the model's origin (after centring)
     * @param yawDeg     turned counter-clockwise (on screen) by this much, before the whole sprite turns
     * @param dx,dz      moved by this much (units) after scaling and turning
     * @param cx,cz      the model point that becomes its origin (to centre models built off-centre)
     * @param tiltDeg    tipped forward around the x axis (after stacking): 90 lays an upright model on its
     *                   side, top pointing forward (+z), e.g. a rocket that flies nose-first
     */
    public record Part(ObjModel model, float y, Colormap colormap, Map<String, Integer> materials, float scale,
                       float yawDeg, float dx, float dz, float cx, float cz, float tiltDeg) {

        /** Unscaled, unmoved, at its own origin. */
        public Part(ObjModel model, float y, Colormap colormap) {
            this(model, y, colormap, Map.of(), 1, 0, 0, 0, 0, 0, 0);
        }

        public Part(ObjModel model, float y, Colormap colormap, Map<String, Integer> materials, float scale,
                    float yawDeg, float dx, float dz, float cx, float cz) {
            this(model, y, colormap, materials, scale, yawDeg, dx, dz, cx, cz, 0);
        }
    }

    /**
     * The rendered image at {@code supersample} times the final size, plus what {@link Finisher} needs to
     * draw lines: per pixel the depth (bigger = nearer the camera) and which face it shows.
     */
    public static final class Frame {
        public final int width, height;
        public final int[] color;       // shaded RGB
        public final float[] depth;     // NEGATIVE_INFINITY where empty
        public final int[] face;        // index into normals, -1 where empty
        public final List<float[]> normals = new ArrayList<>();

        Frame(int width, int height) {
            this.width = width;
            this.height = height;
            color = new int[width * height];
            depth = new float[width * height];
            face = new int[width * height];
            Arrays.fill(depth, Float.NEGATIVE_INFINITY);
            Arrays.fill(face, -1);
        }

        public boolean covered(int i) {
            return face[i] >= 0;
        }
    }

    private Rasterizer() {
    }

    /**
     * @param width,height final sprite size in pixels (the frame is {@code supersample} times bigger)
     * @param anchorX,anchorY final pixel (from the bottom-left) where the model's origin (0, 0, 0) lands
     */
    public static Frame render(List<Part> parts, float yawDeg, Style style, int width, int height,
                               float anchorX, float anchorY) {
        int ss = style.supersample();
        Frame frame = new Frame(width * ss, height * ss);
        float scale = style.pixelsPerUnit() * ss;
        float originX = anchorX * ss, originY = (height - anchorY) * ss;

        double yaw = Math.toRadians(yawDeg), pitch = Math.toRadians(style.pitchDeg());
        float cosA = (float) Math.cos(yaw), sinA = (float) Math.sin(yaw);
        float cosP = (float) Math.cos(pitch), sinP = (float) Math.sin(pitch);
        float[] light = normalize(style.light().clone());
        float[] toCamera = {0, cosP, sinP};

        float[] wx = new float[3], wy = new float[3], wz = new float[3];
        float[] sx = new float[3], sy = new float[3], sd = new float[3];
        for (Part part : parts) {
            double partYaw = Math.toRadians(part.yawDeg());
            float pc = (float) Math.cos(partYaw), ps = (float) Math.sin(partYaw), k = part.scale();
            double tilt = Math.toRadians(part.tiltDeg());
            float tc = (float) Math.cos(tilt), ts = (float) Math.sin(tilt);
            for (ObjModel.Triangle t : part.model().triangles()) {
                for (int i = 0; i < 3; i++) {
                    // Place the part: centre, scale, turn, move (all in the sprite's own space)...
                    float px = (t.x()[i] - part.cx()) * k, pz0 = (t.z()[i] - part.cz()) * k;
                    // Tip the stacked part forward around the x axis (top towards +z).
                    float py0 = t.y()[i] * k + part.y();
                    float py = py0 * tc - pz0 * ts, pz = py0 * ts + pz0 * tc;
                    float x = px * pc + pz * ps + part.dx(), z = -px * ps + pz * pc + part.dz();
                    // ...then turn the whole sprite around the vertical axis (counter-clockwise on screen).
                    wx[i] = x * cosA + z * sinA;
                    wz[i] = -x * sinA + z * cosA;
                    wy[i] = py;
                    // Tilted orthographic camera: screen-up mixes "north" (-z) and height (y).
                    float up = -wz[i] * cosP + wy[i] * sinP;
                    sd[i] = wy[i] * cosP + wz[i] * sinP;
                    sx[i] = originX + wx[i] * scale;
                    sy[i] = originY - up * scale;
                }
                float[] n = faceNormal(wx, wy, wz);
                if (n == null) continue; // degenerate (zero-area) triangle
                if (dot(n, toCamera) < 0) { // models are drawn two-sided: face the camera
                    n[0] = -n[0];
                    n[1] = -n[1];
                    n[2] = -n[2];
                }
                int faceId = frame.normals.size();
                frame.normals.add(n);
                float shade = celShade(style, dot(n, light));
                ObjModel.Material material = part.model().material(t.material());
                int flat = material.textured() ? -1
                        : part.materials().getOrDefault(t.material(), material.color()) & 0xFFFFFF;
                drawTriangle(frame, t, part.colormap(), flat, sx, sy, sd, faceId, shade, style);
            }
        }
        return frame;
    }

    /** Brightness step for a surface whose normal makes cos-angle {@code nl} with the light. */
    static float celShade(Style style, float nl) {
        float[] bands = style.bands();
        int step = 0;
        while (step < bands.length && nl >= bands[step]) step++;
        return style.bandLight()[step];
    }

    /** @param flat the triangle's colour, or -1 to read it from the colormap at its texture coordinates */
    private static void drawTriangle(Frame f, ObjModel.Triangle t, Colormap colormap, int flat, float[] sx, float[] sy,
                                     float[] sd, int faceId, float shade, Style style) {
        int minX = Math.max(0, (int) Math.floor(Math.min(sx[0], Math.min(sx[1], sx[2]))));
        int maxX = Math.min(f.width - 1, (int) Math.ceil(Math.max(sx[0], Math.max(sx[1], sx[2]))));
        int minY = Math.max(0, (int) Math.floor(Math.min(sy[0], Math.min(sy[1], sy[2]))));
        int maxY = Math.min(f.height - 1, (int) Math.ceil(Math.max(sy[0], Math.max(sy[1], sy[2]))));
        float area = edge(sx[0], sy[0], sx[1], sy[1], sx[2], sy[2]);
        if (Math.abs(area) < 1e-6f) return; // seen edge-on: covers no pixels

        // How far the darkest step leans towards the shade tint (brighter steps lean less).
        float maxLight = style.bandLight()[style.bandLight().length - 1];
        float minLight = style.bandLight()[0];
        float tint = maxLight > minLight ? style.shadeTintAmount() * (maxLight - shade) / (maxLight - minLight) : 0;
        int tr = (style.shadeTint() >> 16) & 255, tg = (style.shadeTint() >> 8) & 255, tb = style.shadeTint() & 255;

        for (int py = minY; py <= maxY; py++) {
            float cy = py + 0.5f;
            for (int px = minX; px <= maxX; px++) {
                float cx = px + 0.5f;
                // Barycentric weights: how much of each corner this pixel centre is made of.
                float w0 = edge(sx[1], sy[1], sx[2], sy[2], cx, cy) / area;
                float w1 = edge(sx[2], sy[2], sx[0], sy[0], cx, cy) / area;
                float w2 = 1 - w0 - w1;
                if (w0 < 0 || w1 < 0 || w2 < 0) continue;
                float d = w0 * sd[0] + w1 * sd[1] + w2 * sd[2];
                int i = py * f.width + px;
                if (d <= f.depth[i]) continue; // something nearer is already there
                f.depth[i] = d;
                f.face[i] = faceId;
                int base = flat;
                if (base < 0) {
                    float u = w0 * t.u()[0] + w1 * t.u()[1] + w2 * t.u()[2];
                    float v = w0 * t.v()[0] + w1 * t.v()[1] + w2 * t.v()[2];
                    base = colormap.sample(u, v);
                }
                float r = ((base >> 16) & 255) * shade, g = ((base >> 8) & 255) * shade, b = (base & 255) * shade;
                f.color[i] = Colormap.rgb(r + (tr * shade - r) * tint, g + (tg * shade - g) * tint,
                        b + (tb * shade - b) * tint);
            }
        }
    }

    /** Twice the signed area of triangle (a, b, p): which side of line a-b the point p is on. */
    private static float edge(float ax, float ay, float bx, float by, float px, float py) {
        return (bx - ax) * (py - ay) - (by - ay) * (px - ax);
    }

    private static float[] faceNormal(float[] x, float[] y, float[] z) {
        float ux = x[1] - x[0], uy = y[1] - y[0], uz = z[1] - z[0];
        float vx = x[2] - x[0], vy = y[2] - y[0], vz = z[2] - z[0];
        float[] n = {uy * vz - uz * vy, uz * vx - ux * vz, ux * vy - uy * vx};
        float len = (float) Math.sqrt(dot(n, n));
        if (len < 1e-9f) return null;
        n[0] /= len;
        n[1] /= len;
        n[2] /= len;
        return n;
    }

    static float[] normalize(float[] v) {
        float len = (float) Math.sqrt(dot(v, v));
        for (int i = 0; i < v.length; i++) v[i] /= len;
        return v;
    }

    static float dot(float[] a, float[] b) {
        return a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
    }
}
