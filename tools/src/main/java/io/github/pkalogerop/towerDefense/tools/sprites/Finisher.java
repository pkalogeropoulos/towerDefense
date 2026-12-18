package io.github.pkalogerop.towerDefense.tools.sprites;

import java.awt.image.BufferedImage;

/**
 * Turns a rendered {@link Rasterizer.Frame} into the final sprite, in the order a 2D artist would ink one:
 * <ol>
 *   <li><b>Lines</b> where two faces meet at a sharp angle (creases) or one part is in front of another
 *       (overlaps), in a darker shade of the surface colour;</li>
 *   <li><b>Outline</b> around the whole silhouette, so the sprite reads clearly on any ground;</li>
 *   <li><b>Shrink</b> to the final size, averaging the supersampled pixels (smooth, anti-aliased edges);</li>
 *   <li><b>Drop shadow</b> under everything, offset and blurred.</li>
 * </ol>
 */
public final class Finisher {

    /** Depth jump (model units) that counts as one part being in front of another. */
    private static final float OVERLAP_DEPTH = 0.05f;

    private Finisher() {
    }

    /**
     * @param outline draw the silhouette outline (off for ground tiles, which must join seamlessly)
     * @param shadow  draw the drop shadow (off for tiles and for turret heads, whose base casts it)
     */
    public static BufferedImage finish(Rasterizer.Frame f, Style style, boolean outline, boolean shadow) {
        int ss = style.supersample();
        int w = f.width, h = f.height;
        int[] color = f.color.clone();

        // 1. Lines: mark pixels on a crease or overlap edge, widen them, darken them.
        if (style.lineWidth() > 0) {
            boolean[] line = edges(f, style);
            int radius = Math.max(0, Math.round(style.lineWidth() * ss / 2f) - 1);
            line = dilate(line, w, h, radius);
            for (int i = 0; i < line.length; i++) {
                if (line[i] && f.covered(i)) color[i] = darken(color[i], style.lineDarken());
            }
        }

        // 2. Outline: everything within outlineWidth of the silhouette, behind the model.
        boolean[] covered = new boolean[w * h];
        for (int i = 0; i < covered.length; i++) covered[i] = f.covered(i);
        boolean[] outlined = outline && style.outlineWidth() > 0
                ? dilate(covered, w, h, Math.round(style.outlineWidth() * ss)) : covered;

        // 3. Shrink: average each ss x ss block (colour weighted by coverage, i.e. premultiplied alpha).
        int fw = w / ss, fh = h / ss;
        float[] a = new float[fw * fh], r = new float[fw * fh], g = new float[fw * fh], b = new float[fw * fh];
        int oc = style.outlineColor();
        float oa = ((oc >>> 24) & 255) / 255f;
        float or = (oc >> 16) & 255, og = (oc >> 8) & 255, ob = oc & 255;
        float n = ss * ss;
        for (int y = 0; y < fh; y++) {
            for (int x = 0; x < fw; x++) {
                float sa = 0, sr = 0, sg = 0, sb = 0;
                for (int dy = 0; dy < ss; dy++) {
                    int row = (y * ss + dy) * w + x * ss;
                    for (int dx = 0; dx < ss; dx++) {
                        int i = row + dx;
                        if (covered[i]) {
                            int c = color[i];
                            sa += 1;
                            sr += (c >> 16) & 255;
                            sg += (c >> 8) & 255;
                            sb += c & 255;
                        } else if (outlined[i]) {
                            sa += oa;
                            sr += or * oa;
                            sg += og * oa;
                            sb += ob * oa;
                        }
                    }
                }
                int o = y * fw + x;
                a[o] = sa / n;
                r[o] = sr / n;
                g[o] = sg / n;
                b[o] = sb / n;
            }
        }

        // 4. Drop shadow: the sprite's own alpha, moved, blurred and faded, drawn underneath.
        if (shadow && style.shadowAlpha() > 0) {
            float[] sh = blur(shift(a, fw, fh, Math.round(style.shadowOffsetX()), Math.round(style.shadowOffsetY())),
                    fw, fh, Math.round(style.shadowBlur()));
            for (int i = 0; i < a.length; i++) {
                float s = sh[i] * style.shadowAlpha() * (1 - a[i]); // only where the sprite doesn't cover
                // The shadow is black-ish (the outline colour), premultiplied like the rest.
                r[i] += or * s;
                g[i] += og * s;
                b[i] += ob * s;
                a[i] += s;
            }
        }

        BufferedImage img = new BufferedImage(fw, fh, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < fh; y++) {
            for (int x = 0; x < fw; x++) {
                int o = y * fw + x;
                float alpha = Math.min(1, a[o]);
                if (alpha <= 0) continue;
                int argb = (Math.round(alpha * 255) << 24)
                        | Colormap.rgb(r[o] / a[o], g[o] / a[o], b[o] / a[o]); // un-premultiply
                img.setRGB(x, y, argb);
            }
        }
        return img;
    }

    /**
     * Only the soft shadow of the silhouette, not offset: for flying things, whose shadow the game draws on the
     * ground below them (the gap between shadow and craft is what makes it look airborne).
     */
    public static BufferedImage shadowOnly(Rasterizer.Frame f, Style style) {
        int ss = style.supersample();
        int fw = f.width / ss, fh = f.height / ss;
        float[] a = new float[fw * fh];
        for (int y = 0; y < fh; y++) {
            for (int x = 0; x < fw; x++) {
                int n = 0;
                for (int dy = 0; dy < ss; dy++) {
                    for (int dx = 0; dx < ss; dx++) if (f.covered((y * ss + dy) * f.width + x * ss + dx)) n++;
                }
                a[y * fw + x] = n / (float) (ss * ss);
            }
        }
        a = blur(a, fw, fh, Math.max(1, Math.round(style.shadowBlur())));
        int rgb = style.outlineColor() & 0xFFFFFF;
        BufferedImage img = new BufferedImage(fw, fh, BufferedImage.TYPE_INT_ARGB);
        for (int i = 0; i < a.length; i++) {
            int alpha = Math.round(Math.min(1, a[i]) * style.shadowAlpha() * 255);
            if (alpha > 0) img.setRGB(i % fw, i / fw, alpha << 24 | rgb);
        }
        return img;
    }

    /** Pixels next to a sharp crease or an overlap (a big depth jump), on both sides. */
    static boolean[] edges(Rasterizer.Frame f, Style style) {
        int w = f.width, h = f.height;
        boolean[] line = new boolean[w * h];
        float creaseCos = style.creaseDeg() > 0 ? (float) Math.cos(Math.toRadians(style.creaseDeg())) : -2;
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int i = y * w + x;
                if (!f.covered(i)) continue;
                if (x + 1 < w) check(f, line, i, i + 1, creaseCos);
                if (y + 1 < h) check(f, line, i, i + w, creaseCos);
            }
        }
        return line;
    }

    private static void check(Rasterizer.Frame f, boolean[] line, int i, int j, float creaseCos) {
        if (!f.covered(j) || f.face[i] == f.face[j]) return; // silhouettes are the outline's job
        boolean overlap = Math.abs(f.depth[i] - f.depth[j]) > OVERLAP_DEPTH;
        boolean crease = Rasterizer.dot(f.normals.get(f.face[i]), f.normals.get(f.face[j])) < creaseCos;
        if (overlap) {
            // Ink only the far side, so the nearer part keeps its full shape.
            line[f.depth[i] < f.depth[j] ? i : j] = true;
        } else if (crease) {
            line[i] = true;
            line[j] = true;
        }
    }

    /** Grows the true pixels by {@code radius} (a round brush). */
    static boolean[] dilate(boolean[] in, int w, int h, int radius) {
        if (radius <= 0) return in;
        boolean[] out = new boolean[in.length];
        int r2 = radius * radius;
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                if (!in[y * w + x]) continue;
                for (int dy = -radius; dy <= radius; dy++) {
                    int yy = y + dy;
                    if (yy < 0 || yy >= h) continue;
                    for (int dx = -radius; dx <= radius; dx++) {
                        int xx = x + dx;
                        if (xx < 0 || xx >= w || dx * dx + dy * dy > r2) continue;
                        out[yy * w + xx] = true;
                    }
                }
            }
        }
        return out;
    }

    private static float[] shift(float[] in, int w, int h, int dx, int dy) {
        float[] out = new float[in.length];
        for (int y = 0; y < h; y++) {
            int sy = y - dy;
            if (sy < 0 || sy >= h) continue;
            for (int x = 0; x < w; x++) {
                int sx = x - dx;
                if (sx >= 0 && sx < w) out[y * w + x] = in[sy * w + sx];
            }
        }
        return out;
    }

    /** Box blur, horizontal then vertical. */
    private static float[] blur(float[] in, int w, int h, int radius) {
        if (radius <= 0) return in;
        float[] tmp = new float[in.length], out = new float[in.length];
        int size = 2 * radius + 1;
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                float s = 0;
                for (int k = -radius; k <= radius; k++) {
                    int xx = x + k;
                    if (xx >= 0 && xx < w) s += in[y * w + xx];
                }
                tmp[y * w + x] = s / size;
            }
        }
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                float s = 0;
                for (int k = -radius; k <= radius; k++) {
                    int yy = y + k;
                    if (yy >= 0 && yy < h) s += tmp[yy * w + x];
                }
                out[y * w + x] = s / size;
            }
        }
        return out;
    }

    private static int darken(int rgb, float k) {
        return Colormap.rgb(((rgb >> 16) & 255) * k, ((rgb >> 8) & 255) * k, (rgb & 255) * k);
    }
}
