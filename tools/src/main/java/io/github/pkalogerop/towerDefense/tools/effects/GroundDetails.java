package io.github.pkalogerop.towerDefense.tools.effects;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.BiConsumer;

/**
 * Small ground details (flowers, grass tufts, clover, pebbles, patches, cacti, cracks) stamped onto a plain
 * ground tile to make ground variants: the map then isn't one flat colour. Same toon style as the sprites:
 * flat colours, thin navy outline.
 *
 * <p>Every detail stays at least {@link #MARGIN} units inside the tile, so a variant's edges are exactly the
 * plain tile's edges and tiles still join without seams, whatever their neighbours are.
 */
public final class GroundDetails {

    /** Details keep this far (in game units, a tile = 64) from the tile's edges. */
    public static final double MARGIN = 7;
    static final Color OUTLINE = EffectsGenerator.OUTLINE;

    private GroundDetails() {
    }

    /** The variant names that exist, with what they stamp. */
    static final Map<String, BiConsumer<Graphics2D, Random>> DETAILS = Map.of(
            "flowers", (g, r) -> scatter(g, r, 3, GroundDetails::flower),
            "tufts", (g, r) -> scatter(g, r, 3, (gg, x, y, rr) -> tuft(gg, x, y, new Color(0x6f9a4e))),
            "clover", (g, r) -> scatter(g, r, 2, GroundDetails::clover),
            "pebbles", (g, r) -> scatter(g, r, 3, GroundDetails::pebble),
            "patch", GroundDetails::patch,
            "meadow_mix", (g, r) -> {
                scatter(g, r, 1, GroundDetails::flower);
                scatter(g, r, 2, (gg, x, y, rr) -> tuft(gg, x, y, new Color(0x6f9a4e)));
            },
            "dry_tufts", (g, r) -> scatter(g, r, 3, (gg, x, y, rr) -> tuft(gg, x, y, new Color(0xa89a5a))),
            "cactus", (g, r) -> {
                scatter(g, r, 1, GroundDetails::cactus);
                scatter(g, r, 1, GroundDetails::pebble);
            },
            "cracks", GroundDetails::cracks,
            "desert_mix", (g, r) -> {
                scatter(g, r, 2, GroundDetails::pebble);
                scatter(g, r, 1, (gg, x, y, rr) -> tuft(gg, x, y, new Color(0xa89a5a)));
            });

    public static List<String> names() {
        return List.copyOf(DETAILS.keySet());
    }

    /**
     * A copy of {@code plain} with the named details stamped on it. {@code seed} varies the placement, so two
     * variants of the same kind differ.
     */
    public static BufferedImage variant(BufferedImage plain, String name, long seed) {
        BiConsumer<Graphics2D, Random> detail = DETAILS.get(name);
        if (detail == null) throw new IllegalArgumentException("Unknown ground detail '" + name + "', known: " + names());
        BufferedImage out = new BufferedImage(plain.getWidth(), plain.getHeight(), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();
        g.drawImage(plain, 0, 0, null);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.scale(plain.getWidth() / 64.0, plain.getHeight() / 64.0); // draw in game units
        g.clip(new java.awt.geom.Rectangle2D.Double(MARGIN, MARGIN, 64 - 2 * MARGIN, 64 - 2 * MARGIN));
        detail.accept(g, new Random(seed));
        g.dispose();
        return out;
    }

    /** Something drawn at (x, y) in game units. */
    private interface Stamp {
        void at(Graphics2D g, double x, double y, Random r);
    }

    /** {@code count} stamps at random spots, inside the margin (with room for their size) and not too close. */
    private static void scatter(Graphics2D g, Random r, int count, Stamp stamp) {
        double inset = MARGIN + 7;
        double[][] spots = new double[count][];
        for (int i = 0; i < count; i++) {
            double x = 0, y = 0;
            for (int attempt = 0; attempt < 20; attempt++) {
                x = inset + r.nextDouble() * (64 - 2 * inset);
                y = inset + r.nextDouble() * (64 - 2 * inset);
                boolean free = true;
                for (int j = 0; j < i; j++) free &= Math.hypot(spots[j][0] - x, spots[j][1] - y) > 15;
                if (free) break;
            }
            spots[i] = new double[] {x, y};
            stamp.at(g, x, y, r);
        }
    }

    private static void inked(Graphics2D g, Shape s, Color fill, float outline) {
        g.setColor(fill);
        g.fill(s);
        g.setColor(OUTLINE);
        g.setStroke(new BasicStroke(outline, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(s);
    }

    private static Ellipse2D circle(double cx, double cy, double r) {
        return new Ellipse2D.Double(cx - r, cy - r, 2 * r, 2 * r);
    }

    private static final Color[] PETALS = {new Color(0xfff4dc), new Color(0xef6f5e), new Color(0xffd166), new Color(0xb48cf2)};

    /** A little five-petal flower in a meadow colour, with a gold heart. */
    static void flower(Graphics2D g, double x, double y, Random r) {
        Color petal = PETALS[r.nextInt(PETALS.length)];
        for (int i = 0; i < 5; i++) {
            double a = i * Math.PI * 2 / 5 + r.nextDouble();
            inked(g, circle(x + Math.cos(a) * 2.6, y + Math.sin(a) * 2.6, 2), petal, 0.6f);
        }
        g.setColor(petal == PETALS[2] ? new Color(0xef6f5e) : PETALS[2]);
        g.fill(circle(x, y, 1.5));
    }

    /** A tuft of three or four blades of grass. */
    static void tuft(Graphics2D g, double x, double y, Color blade) {
        for (int i = -1; i <= 1; i++) {
            Path2D p = new Path2D.Double();
            p.moveTo(x + i * 2.5 - 1.3, y + 3);
            p.quadTo(x + i * 3.5, y - 2, x + i * 4.5, y - 5.5 + Math.abs(i));
            p.quadTo(x + i * 2.5 + 0.2, y - 1, x + i * 2.5 + 1.3, y + 3);
            p.closePath();
            inked(g, p, blade, 0.6f);
        }
    }

    /** A three-leaf clover. */
    static void clover(Graphics2D g, double x, double y, Random r) {
        double turn = r.nextDouble() * Math.PI;
        for (int i = 0; i < 3; i++) {
            double a = turn + i * Math.PI * 2 / 3;
            inked(g, circle(x + Math.cos(a) * 2.4, y + Math.sin(a) * 2.4, 2.3), new Color(0x5f8f45), 0.6f);
        }
    }

    /** A small grey pebble with a light top. */
    static void pebble(Graphics2D g, double x, double y, Random r) {
        double w = 3 + r.nextDouble() * 2.5, h = w * (0.6 + r.nextDouble() * 0.2);
        inked(g, new Ellipse2D.Double(x - w, y - h, 2 * w, 2 * h), new Color(0x9aa3ad), 0.7f);
        g.setColor(new Color(0xc9ced4));
        g.fill(new Ellipse2D.Double(x - w * 0.6, y - h * 0.8, w * 1.1, h * 0.8));
    }

    /** A slightly darker patch of ground: soft, no outline. */
    static void patch(Graphics2D g, Random r) {
        g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.16f));
        g.setColor(new Color(0x2e3a20));
        double cx = 26 + r.nextDouble() * 12, cy = 26 + r.nextDouble() * 12;
        for (int i = 0; i < 5; i++) {
            g.fill(circle(cx + (r.nextDouble() - 0.5) * 14, cy + (r.nextDouble() - 0.5) * 14, 6 + r.nextDouble() * 4));
        }
        g.setComposite(AlphaComposite.SrcOver);
    }

    /** A small cactus sprout: a stem with two arms. */
    static void cactus(Graphics2D g, double x, double y, Random r) {
        Color green = new Color(0x6fae5a);
        inked(g, new java.awt.geom.RoundRectangle2D.Double(x - 2.2, y - 8, 4.4, 12, 4.4, 4.4), green, 0.7f);
        inked(g, new java.awt.geom.RoundRectangle2D.Double(x - 6.5, y - 5, 3.4, 6, 3.4, 3.4), green, 0.7f);
        inked(g, new java.awt.geom.RoundRectangle2D.Double(x + 3.1, y - 7, 3.4, 6, 3.4, 3.4), green, 0.7f);
    }

    /** Thin dry cracks in the ground. */
    static void cracks(Graphics2D g, Random r) {
        g.setColor(new Color(0x9c7a4f));
        g.setStroke(new BasicStroke(0.9f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        for (int c = 0; c < 2; c++) {
            double x = 18 + r.nextDouble() * 28, y = 18 + r.nextDouble() * 28, a = r.nextDouble() * Math.PI * 2;
            Path2D p = new Path2D.Double();
            p.moveTo(x, y);
            for (int i = 0; i < 4; i++) {
                a += (r.nextDouble() - 0.5) * 1.2;
                x += Math.cos(a) * 4;
                y += Math.sin(a) * 4;
                p.lineTo(x, y);
            }
            g.draw(p);
        }
    }
}
