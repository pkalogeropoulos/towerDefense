package io.github.pkalogerop.towerDefense.tools.sprites;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.util.Map;

/**
 * The palette image the models are coloured from, with OUR colour changes applied.
 *
 * <p>Kenney's 3D kits colour every model from one small "colormap" image: a grid of colour swatches, each a
 * vertical gradient. A triangle's texture coordinates pick a spot in it. Recolouring the swatches therefore
 * recolours every model that uses them, consistently. That is the main way {@link Style} gives the art its
 * own palette:
 * <ul>
 *   <li>{@code swatches}: replace whole swatches ("column,row" in the grid, counted from the top-left) with
 *       a new colour, keeping the swatch's light-to-dark gradient;</li>
 *   <li>{@code hueShift}, {@code saturation}, {@code brightness}: then adjust everything.</li>
 * </ul>
 */
public final class Colormap {

    /** Swatch size in Kenney's 512 x 512 colormap: 16 columns x 4 rows. */
    static final int SWATCH_W = 32, SWATCH_H = 128;

    private final BufferedImage image;

    private Colormap(BufferedImage image) {
        this.image = image;
    }

    /**
     * @param swatches  "column,row" to replacement colour (#rrggbb)
     * @param hueShift  degrees added to every colour's hue
     */
    public static Colormap recoloured(BufferedImage source, Map<String, Integer> swatches,
                                      float hueShift, float saturation, float brightness) {
        int w = source.getWidth(), h = source.getHeight();
        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) out.setRGB(x, y, source.getRGB(x, y));
        }
        for (Map.Entry<String, Integer> e : swatches.entrySet()) {
            String[] cr = e.getKey().split(",");
            replaceSwatch(out, Integer.parseInt(cr[0].strip()), Integer.parseInt(cr[1].strip()), e.getValue());
        }
        if (hueShift != 0 || saturation != 1 || brightness != 1) {
            float[] hsb = new float[3];
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) {
                    int rgb = out.getRGB(x, y);
                    Color.RGBtoHSB((rgb >> 16) & 255, (rgb >> 8) & 255, rgb & 255, hsb);
                    float hue = hsb[0] + hueShift / 360f;
                    out.setRGB(x, y, Color.HSBtoRGB(hue - (float) Math.floor(hue),
                            clamp01(hsb[1] * saturation), clamp01(hsb[2] * brightness)));
                }
            }
        }
        return new Colormap(out);
    }

    public static Colormap of(BufferedImage image) {
        return recoloured(image, Map.of(), 0, 1, 1);
    }

    /**
     * Repaints one swatch in {@code target}, keeping each pixel's brightness relative to the swatch's average
     * (so a gradient stays a gradient, just in the new colour).
     */
    private static void replaceSwatch(BufferedImage img, int col, int row, int target) {
        int x0 = col * SWATCH_W, y0 = row * SWATCH_H;
        int x1 = Math.min(img.getWidth(), x0 + SWATCH_W), y1 = Math.min(img.getHeight(), y0 + SWATCH_H);
        double sum = 0;
        int n = 0;
        for (int y = y0; y < y1; y++) {
            for (int x = x0; x < x1; x++) {
                sum += luminance(img.getRGB(x, y));
                n++;
            }
        }
        double mean = n == 0 ? 1 : Math.max(1e-3, sum / n);
        int tr = (target >> 16) & 255, tg = (target >> 8) & 255, tb = target & 255;
        for (int y = y0; y < y1; y++) {
            for (int x = x0; x < x1; x++) {
                double k = luminance(img.getRGB(x, y)) / mean;
                img.setRGB(x, y, rgb(tr * k, tg * k, tb * k));
            }
        }
    }

    /** Colour at texture coordinates (u, v); v = 0 is the BOTTOM of the image, as in OBJ files. */
    public int sample(float u, float v) {
        int w = image.getWidth(), h = image.getHeight();
        int x = Math.max(0, Math.min(w - 1, (int) (u * w)));
        int y = Math.max(0, Math.min(h - 1, (int) ((1 - v) * h)));
        return image.getRGB(x, y) & 0xFFFFFF;
    }

    public BufferedImage image() {
        return image;
    }

    static double luminance(int rgb) {
        return 0.299 * ((rgb >> 16) & 255) + 0.587 * ((rgb >> 8) & 255) + 0.114 * (rgb & 255);
    }

    static int rgb(double r, double g, double b) {
        return (clamp255(r) << 16) | (clamp255(g) << 8) | clamp255(b);
    }

    private static int clamp255(double c) {
        return (int) Math.max(0, Math.min(255, Math.round(c)));
    }

    private static float clamp01(float f) {
        return Math.max(0, Math.min(1, f));
    }
}
