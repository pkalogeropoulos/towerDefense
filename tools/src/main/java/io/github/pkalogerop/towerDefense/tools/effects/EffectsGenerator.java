package io.github.pkalogerop.towerDefense.tools.effects;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.Area;
import java.awt.geom.Ellipse2D;
import java.awt.geom.GeneralPath;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Random;
import java.util.function.Consumer;
import javax.imageio.ImageIO;

/**
 * Draws the game's effect images (explosions, sparks, puffs, rings, the Snare net, energy orbs) in the same
 * "toon" style as the 3D-rendered sprites: flat colour bands, a thin navy outline, no soft airbrushed
 * gradients. Everything is drawn in code, so a colour or size is one number here, and
 * {@code gradlew drawEffects} redraws them all into assets-raw/sprites.
 *
 * <p>Image sizes and key points stay as the game expects them: the flash's base is 14 px above the bottom
 * of its image, the explosion's fire disc has a 30 px radius, and so on (see GameScreen's constants).
 *
 * <p>Each image is drawn 4 times bigger with anti-aliasing, then shrunk by averaging: smooth edges.
 */
public final class EffectsGenerator {

    /** The outline colour of the 3D sprites (render.json, style "meadow"). */
    static final Color OUTLINE = new Color(0x1b2033);
    private static final int SS = 4;

    private EffectsGenerator() {
    }

    /** Every effect: file name (without .png) to {size, drawing}. */
    static Map<String, Effect> effects() {
        Map<String, Effect> e = new LinkedHashMap<>();
        e.put("fx_flash", new Effect(64, EffectsGenerator::flash));
        e.put("fx_spark", new Effect(64, g -> star(g, new Color(0xfff6d5), new Color(0xffd166))));
        e.put("fx_frost", new Effect(64, g -> star(g, new Color(0xe6f8ff), new Color(0x7fd1e8))));
        e.put("fx_scorch", new Effect(64, EffectsGenerator::scorch));
        e.put("fx_explosion", new Effect(64, EffectsGenerator::explosion));
        e.put("fx_ring", new Effect(64, EffectsGenerator::ring));
        e.put("fx_dust", new Effect(64, g -> puff(g, new Color(0xead7ae), new Color(0xcdb487), 7)));
        e.put("fx_contrail", new Effect(16, g -> puff(g, new Color(0xf6f8ff), new Color(0xcfd6e6), 3)));
        e.put("bullet_fear", new Effect(64, g -> orb(g, 11, new Color(0xb48cf2), new Color(0x7a4fc9))));
        e.put("bullet_tesla", new Effect(20, g -> orb(g, 22, new Color(0xc9c2ff), new Color(0x8a7cf0))));
        e.put("net", new Effect(48, EffectsGenerator::net));
        e.put("fx_cloud", new Effect(64, EffectsGenerator::cloud));
        return e;
    }

    /** One effect image: square, {@code size} pixels, drawn by {@code draw} on a size*4 canvas. */
    record Effect(int size, Consumer<Graphics2D> draw) {
    }

    /** Command line: {@code [folder] [resolution]}; resolution 2 = twice the pixels (the game draws them at half). */
    public static void main(String[] args) throws IOException {
        Path out = Path.of(args.length > 0 ? args[0] : "assets-raw/sprites");
        int resolution = args.length > 1 ? Integer.parseInt(args[1]) : 1;
        Files.createDirectories(out);
        for (Map.Entry<String, Effect> e : effects().entrySet()) {
            ImageIO.write(render(e.getValue(), resolution), "png", out.resolve(e.getKey() + ".png").toFile());
        }
        System.out.printf("Effects: %d images at %dx -> %s%n", effects().size(), resolution, out);
    }

    static BufferedImage render(Effect effect) {
        return render(effect, 1);
    }

    /**
     * Draws an effect big, then shrinks it to {@code size * resolution} pixels (premultiplied box average: no
     * dark fringes). Sizes in this class are game units; resolution 2 gives twice the pixels for sharp big screens.
     */
    static BufferedImage render(Effect effect, int resolution) {
        int px = effect.size() * resolution;
        int big = px * SS;
        BufferedImage canvas = new BufferedImage(big, big, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = canvas.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.scale(SS * px / 64.0, SS * px / 64.0); // every drawing works in a 64 x 64 space
        effect.draw().accept(g);
        g.dispose();
        BufferedImage out = new BufferedImage(px, px, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < px; y++) {
            for (int x = 0; x < px; x++) {
                double a = 0, r = 0, gr = 0, b = 0;
                for (int dy = 0; dy < SS; dy++) {
                    for (int dx = 0; dx < SS; dx++) {
                        int c = canvas.getRGB(x * SS + dx, y * SS + dy);
                        double ca = (c >>> 24) / 255.0;
                        a += ca;
                        r += ((c >> 16) & 255) * ca;
                        gr += ((c >> 8) & 255) * ca;
                        b += (c & 255) * ca;
                    }
                }
                if (a <= 0) continue;
                int n = SS * SS;
                out.setRGB(x, y, ((int) Math.round(a / n * 255) << 24) | ((int) Math.round(r / a) << 16)
                        | ((int) Math.round(gr / a) << 8) | (int) Math.round(b / a));
            }
        }
        return out;
    }

    /** Fills a shape and draws its outline (thickness in 64-space pixels). */
    private static void inked(Graphics2D g, Shape s, Color fill, float outline) {
        g.setColor(fill);
        g.fill(s);
        if (outline > 0) {
            g.setColor(OUTLINE);
            g.setStroke(new BasicStroke(outline, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.draw(s);
        }
    }

    private static Ellipse2D circle(double cx, double cy, double r) {
        return new Ellipse2D.Double(cx - r, cy - r, 2 * r, 2 * r);
    }

    /** Muzzle flash: a toon flame pointing up, its rounded base 14 px above the bottom (y = 50 from the top). */
    static void flash(Graphics2D g) {
        Path2D outer = flame(32, 50, 9, 46);
        inked(g, outer, new Color(0xffa54a), 1.6f);
        g.setColor(new Color(0xffd36b));
        g.fill(flame(32, 49, 6, 34));
        g.setColor(new Color(0xfff6cf));
        g.fill(flame(32, 48, 3.2, 20));
    }

    /** A teardrop: round base of radius {@code r} centred at (cx, baseY), tip {@code length} above it. */
    private static Path2D flame(double cx, double baseY, double r, double length) {
        Path2D p = new Path2D.Double();
        p.moveTo(cx, baseY - length);
        p.curveTo(cx + r * 0.6, baseY - length * 0.55, cx + r * 1.15, baseY - r * 0.6, cx + r, baseY);
        p.curveTo(cx + r * 0.9, baseY + r * 1.1, cx - r * 0.9, baseY + r * 1.1, cx - r, baseY);
        p.curveTo(cx - r * 1.15, baseY - r * 0.6, cx - r * 0.6, baseY - length * 0.55, cx, baseY - length);
        p.closePath();
        return p;
    }

    /** A 4-point star with a smaller diagonal one behind it: hit sparks and frost shards. */
    static void star(Graphics2D g, Color core, Color rim) {
        inked(g, starShape(32, 32, 14, 3.5, Math.PI / 4), rim, 1.4f);
        inked(g, starShape(32, 32, 24, 5, 0), rim, 1.6f);
        g.setColor(core);
        g.fill(starShape(32, 32, 17, 3, 0));
    }

    private static Path2D starShape(double cx, double cy, double outer, double inner, double rot) {
        Path2D p = new Path2D.Double();
        for (int i = 0; i < 8; i++) {
            double a = rot + i * Math.PI / 4 - Math.PI / 2, r = i % 2 == 0 ? outer : inner;
            double x = cx + Math.cos(a) * r, y = cy + Math.sin(a) * r;
            if (i == 0) p.moveTo(x, y); else p.lineTo(x, y);
        }
        p.closePath();
        return p;
    }

    /** A scorch mark: an irregular dark soil stain in two flat tones (fits grass and sand), no outline. */
    static void scorch(Graphics2D g) {
        Random rnd = new Random(7);
        g.setColor(new Color(0x3b2f2a, false));
        g.setComposite(java.awt.AlphaComposite.getInstance(java.awt.AlphaComposite.SRC_OVER, 0.55f));
        g.fill(blob(32, 32, 24, 9, 0.22, rnd));
        g.setComposite(java.awt.AlphaComposite.getInstance(java.awt.AlphaComposite.SRC_OVER, 0.5f));
        g.setColor(new Color(0x231b18));
        g.fill(blob(32, 32, 13, 7, 0.3, rnd));
        for (int i = 0; i < 6; i++) { // a few burnt flecks around it
            double a = rnd.nextDouble() * Math.PI * 2, d = 20 + rnd.nextDouble() * 8;
            g.fill(circle(32 + Math.cos(a) * d, 32 + Math.sin(a) * d, 1.5 + rnd.nextDouble() * 1.5));
        }
    }

    /** A lumpy closed shape: radius {@code r} with {@code bumps} bumps of relative size {@code jitter}. */
    private static Shape blob(double cx, double cy, double r, int bumps, double jitter, Random rnd) {
        GeneralPath p = new GeneralPath();
        int n = bumps * 2;
        double[] rs = new double[n];
        for (int i = 0; i < n; i++) rs[i] = r * (1 + (i % 2 == 0 ? 1 : -0.4) * jitter * (0.6 + rnd.nextDouble() * 0.8));
        for (int i = 0; i <= n; i++) {
            double a0 = (i % n) * Math.PI * 2 / n, a1 = ((i + 1) % n) * Math.PI * 2 / n;
            double x = cx + Math.cos(a0) * rs[i % n], y = cy + Math.sin(a0) * rs[i % n];
            if (i == 0) {
                p.moveTo(x, y);
                continue;
            }
            double am = (a0 - Math.PI / n), rm = (rs[(i - 1) % n] + rs[i % n]) / 2 * 1.05;
            p.quadTo(cx + Math.cos(am) * rm, cy + Math.sin(am) * rm, x, y);
        }
        p.closePath();
        return p;
    }

    /**
     * A toon fireball: a lumpy cloud of fire about 30 px in radius (the game scales it to the blast radius),
     * red rim, orange body, yellow heart, a white-hot centre, and a few smoke puffs.
     */
    static void explosion(Graphics2D g) {
        Area cloud = new Area(circle(32, 32, 21));
        for (int i = 0; i < 8; i++) {
            double a = i * Math.PI / 4 + 0.3;
            cloud.add(new Area(circle(32 + Math.cos(a) * 18, 32 + Math.sin(a) * 18, 10 + (i % 3) * 1.2)));
        }
        Color smoke = new Color(0x6b6670);
        inked(g, circle(14, 16, 6), smoke, 1.3f);
        inked(g, circle(50, 14, 5), smoke, 1.3f);
        inked(g, cloud, new Color(0xe8553b), 1.8f);
        Area body = new Area(circle(32, 32, 17));
        for (int i = 0; i < 6; i++) {
            double a = i * Math.PI / 3;
            body.add(new Area(circle(32 + Math.cos(a) * 13, 32 + Math.sin(a) * 13, 7)));
        }
        g.setColor(new Color(0xf59a3b));
        g.fill(body);
        g.setColor(new Color(0xffd166));
        g.fill(circle(32, 33, 12));
        g.setColor(new Color(0xfff6cf));
        g.fill(circle(31, 33, 6));
    }

    /** The Fear tower's shock ring: violet, with a pale inner line and an outline on both edges. */
    static void ring(Graphics2D g) {
        Area band = new Area(circle(32, 32, 28));
        band.subtract(new Area(circle(32, 32, 21)));
        inked(g, band, new Color(0xb48cf2), 1.5f);
        g.setColor(new Color(0xe9dcff));
        g.setStroke(new BasicStroke(1.8f));
        g.draw(circle(32, 32, 25.5));
    }

    /** A soft cloud puff of three bubbles, lighter on top. {@code outline}: in 64-space pixels / 4. */
    static void puff(Graphics2D g, Color light, Color shade, float outlineScale) {
        Area cloud = new Area(circle(32, 36, 16));
        cloud.add(new Area(circle(20, 38, 11)));
        cloud.add(new Area(circle(44, 37, 12)));
        cloud.add(new Area(circle(33, 24, 13)));
        g.setColor(shade);
        g.fill(cloud);
        Area top = new Area(cloud);
        top.intersect(new Area(circle(30, 22, 26)));
        g.setColor(light);
        g.fill(top);
        g.setColor(new Color(shade.darker().getRed(), shade.darker().getGreen(), shade.darker().getBlue(), 160));
        g.setStroke(new BasicStroke(outlineScale * 0.4f));
        g.draw(cloud);
    }

    /** An energy orb: a glowing ball with a darker rim, a bright core and a highlight. */
    static void orb(Graphics2D g, double r, Color light, Color dark) {
        g.setColor(new Color(light.getRed(), light.getGreen(), light.getBlue(), 90));
        g.fill(circle(32, 32, r * 1.35)); // faint glow
        inked(g, circle(32, 32, r), dark, 1.5f);
        g.setColor(light);
        g.fill(circle(32, 32, r * 0.7));
        g.setColor(Color.WHITE);
        g.fill(circle(32 - r * 0.25, 32 - r * 0.3, r * 0.28));
    }

    /**
     * A soft cloud shadow: a cluster of very blurry dark blobs. The game stretches it over several tiles and
     * draws it faintly, drifting across the map.
     */
    static void cloud(Graphics2D g) {
        double[][] blobs = {{32, 32, 16}, {20, 36, 11}, {44, 34, 12}, {30, 22, 11}, {40, 42, 9}, {22, 26, 8}};
        for (int ring = 10; ring >= 1; ring--) { // stacked, ever smaller, faint layers: a soft falloff
            double grow = 1 + ring * 0.09;
            g.setColor(new Color(0, 0, 0, 22));
            for (double[] b : blobs) g.fill(circle(b[0], b[1], b[2] * grow));
        }
    }

    /** The Snare net: a rope rim and a criss-cross lattice with see-through holes, inked like the sprites. */
    static void net(Graphics2D g) {
        Color rope = new Color(0xd9b77e);
        Shape rim = circle(32, 32, 28);
        Shape inner = circle(32, 32, 25);
        java.awt.Shape oldClip = g.getClip();
        g.clip(inner);
        g.setStroke(new BasicStroke(4.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(OUTLINE);
        for (int i = -4; i <= 4; i++) {
            g.drawLine(i * 9 + 32 - 40, -8, i * 9 + 32 + 40, 72);
            g.drawLine(i * 9 + 32 + 40, -8, i * 9 + 32 - 40, 72);
        }
        g.setStroke(new BasicStroke(2.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(rope);
        for (int i = -4; i <= 4; i++) {
            g.drawLine(i * 9 + 32 - 40, -8, i * 9 + 32 + 40, 72);
            g.drawLine(i * 9 + 32 + 40, -8, i * 9 + 32 - 40, 72);
        }
        g.setClip(oldClip);
        Area ring = new Area(rim);
        ring.subtract(new Area(inner));
        inked(g, ring, rope, 1.4f);
    }
}
