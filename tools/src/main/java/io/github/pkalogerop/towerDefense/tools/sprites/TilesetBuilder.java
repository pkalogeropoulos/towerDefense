package io.github.pkalogerop.towerDefense.tools.sprites;

import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import javax.imageio.ImageIO;

/**
 * Builds the map tileset (one PNG + a Tiled .tsx) from the 3D kit's ground tiles, seen straight down so they
 * join seamlessly on our flat 64 px grid. Configured by the {@code tileset} section of render.json:
 * <ul>
 *   <li>{@code themes}: colour variants of every ground tile (e.g. grass and sand), as palette overrides;</li>
 *   <li>{@code plain}: the empty ground tile (buildable);</li>
 *   <li>{@code roads}: road pieces (straight, corner, split, crossing, end). Each is rendered at the 4 quarter
 *       turns; which map edges a piece's road touches is MEASURED from the image (see {@link #roadEdges}),
 *       and pieces that touch the same edges are kept once;</li>
 *   <li>{@code variants}: per theme, plain ground with small details stamped on (flowers, tufts, pebbles...,
 *       see {@code GroundDetails}): still plain, buildable ground, only livelier. Added last, so tile ids that
 *       maps use never change;</li>
 *   <li>{@code decor}: decorations (trees, rocks). Their tiles only mark the map (and block building); the game
 *       draws the named 3D {@code sprite} in their place, standing up in the 3/4 view.</li>
 * </ul>
 * Every tile gets Tiled properties the game and the map converter read: {@code kind} (plain / road / decor),
 * {@code theme}, {@code roads} (the edges, e.g. "NS"), {@code buildable}, {@code decor} and {@code sprite}.
 */
public final class TilesetBuilder {

    /** A map tile in game units. The tileset's images have {@code resolution} times as many pixels. */
    static final int TILE = 64;
    /**
     * Pixels of copied edge around every tile in the sheet: when the game scales tiles (filtering, mipmaps), a
     * tile may sample a little beyond its border; it then finds its own edge, not its neighbour (no seams).
     */
    static final int EXTRUDE = 4;
    /** Edge order in a "roads" value: north (top of the screen), east, south, west. */
    static final String EDGES = "NESW";

    /** One tile of the set, with its Tiled properties. {@code variant}: a plain tile with ground details. */
    record Tile(BufferedImage image, String kind, String theme, String roads, String decor, String sprite, String variant) {

        Tile(BufferedImage image, String kind, String theme, String roads, String decor, String sprite) {
            this(image, kind, theme, roads, decor, sprite, "");
        }
    }

    private TilesetBuilder() {
    }

    /** Renders the tiles, writes the PNG and the .tsx; returns how many tiles were written. */
    static int build(SpriteRenderer renderer, Style style, JsonValue section, Path root) throws IOException {
        List<Tile> tiles = new ArrayList<>();
        java.util.Map<String, BufferedImage> plains = new java.util.HashMap<>();
        JsonReader reader = new JsonReader();
        for (JsonValue theme = section.get("themes").child; theme != null; theme = theme.next) {
            Style themed = style.withPitch(0).withColors(theme.get("swatches"), theme.get("materials"));
            BufferedImage plain = renderer.render(tileJson(reader, section.getString("plain"), 0), themed, 0).image();
            tiles.add(new Tile(plain, "plain", theme.name, "", "", ""));
            plains.put(theme.name, plain);
            int px = plain.getWidth(); // tile size in pixels (TILE x resolution)
            int grass = plain.getRGB(px / 2, px / 2);
            int road = -1;
            List<BufferedImage> pieces = new ArrayList<>();
            for (JsonValue r = section.get("roads").child; r != null; r = r.next) {
                for (int turn = 0; turn < 4; turn++) {
                    pieces.add(renderer.render(tileJson(reader, r.asString(), turn * 90), themed, 0).image());
                }
            }
            // The road colour: the middle of the piece that has road everywhere around its centre (a crossing),
            // or else simply the middle of the first piece.
            for (BufferedImage p : pieces) {
                if (roadEdges(p, grass, p.getRGB(px / 2, px / 2)).length() == 4) road = p.getRGB(px / 2, px / 2);
            }
            if (road == -1) road = pieces.get(0).getRGB(px / 2, px / 2);
            Set<String> seen = new LinkedHashSet<>();
            for (BufferedImage p : pieces) {
                String edges = roadEdges(p, grass, road);
                if (edges.isEmpty() || !seen.add(edges)) continue; // the same road shape turned a full half
                tiles.add(new Tile(p, "road", theme.name, edges, "", ""));
            }
        }
        JsonValue decor = section.get("decor");
        for (JsonValue d = decor == null ? null : decor.child; d != null; d = d.next) {
            BufferedImage img = renderer.render(tileJson(reader, d.getString("model"), 0), style.withPitch(0), 0).image();
            tiles.add(new Tile(img, "decor", "", "", d.name, d.getString("sprite")));
        }
        // Ground variants last, so adding some never changes the ids of the tiles maps already use.
        JsonValue variants = section.get("variants");
        for (JsonValue theme = variants == null ? null : variants.child; theme != null; theme = theme.next) {
            BufferedImage plain = plains.get(theme.name);
            if (plain == null) throw new IllegalArgumentException("variants for unknown theme " + theme.name);
            int n = 0;
            for (JsonValue v = theme.child; v != null; v = v.next) {
                BufferedImage img = io.github.pkalogerop.towerDefense.tools.effects.GroundDetails.variant(
                        plain, v.asString(), theme.name.hashCode() * 31L + n++);
                tiles.add(new Tile(img, "plain", theme.name, "", "", "", v.asString()));
            }
        }

        int columns = section.getInt("columns", 8);
        BufferedImage sheet = sheet(tiles, columns);
        Path image = root.resolve(section.getString("image"));
        Path tsx = root.resolve(section.getString("tsx"));
        Files.createDirectories(image.getParent());
        ImageIO.write(sheet, "png", image.toFile());
        Files.writeString(tsx, tsx(section.getString("name", "meadow"), tiles, columns, sheet,
                tsx.getParent().relativize(image).toString().replace('\\', '/'), tiles.get(0).image().getWidth()),
                StandardCharsets.UTF_8);
        return tiles.size();
    }

    /**
     * The tiles in a grid, each surrounded by {@link #EXTRUDE} pixels that repeat its own edge: tile i's image
     * starts at margin + col * (size + spacing), with margin = EXTRUDE and spacing = 2 * EXTRUDE.
     */
    static BufferedImage sheet(List<Tile> tiles, int columns) {
        int size = tiles.get(0).image().getWidth(), cell = size + 2 * EXTRUDE;
        int rows = (tiles.size() + columns - 1) / columns;
        BufferedImage sheet = new BufferedImage(columns * cell, rows * cell, BufferedImage.TYPE_INT_ARGB);
        for (int i = 0; i < tiles.size(); i++) {
            BufferedImage t = tiles.get(i).image();
            int x0 = (i % columns) * cell, y0 = (i / columns) * cell;
            for (int y = -EXTRUDE; y < size + EXTRUDE; y++) {
                for (int x = -EXTRUDE; x < size + EXTRUDE; x++) {
                    int sx = Math.max(0, Math.min(size - 1, x)), sy = Math.max(0, Math.min(size - 1, y));
                    sheet.setRGB(x0 + EXTRUDE + x, y0 + EXTRUDE + y, t.getRGB(sx, sy));
                }
            }
        }
        return sheet;
    }

    /** A sprite description for one ground tile: straight down, no outline or shadow, turned {@code yaw}. */
    private static JsonValue tileJson(JsonReader reader, String model, int yaw) {
        return reader.parse("{ name: tile, parts: [\"" + model + "\"], pitchDeg: 0, outline: false, shadow: false, yaw: "
                + yaw + ", size: [" + TILE + ", " + TILE + "] }");
    }

    /**
     * Which edges of a ground tile the road touches, e.g. "NS" for a straight north-south road: the colour just
     * inside the middle of each edge is compared with the grass and the road colour.
     */
    static String roadEdges(BufferedImage tile, int grass, int road) {
        int w = tile.getWidth(), h = tile.getHeight(), in = 3;
        int[][] probes = {{w / 2, in}, {w - 1 - in, h / 2}, {w / 2, h - 1 - in}, {in, h / 2}}; // N E S W
        StringBuilder edges = new StringBuilder();
        for (int i = 0; i < 4; i++) {
            int c = tile.getRGB(probes[i][0], probes[i][1]);
            if (distance(c, road) < distance(c, grass)) edges.append(EDGES.charAt(i));
        }
        return edges.toString();
    }

    private static int distance(int a, int b) {
        int dr = ((a >> 16) & 255) - ((b >> 16) & 255), dg = ((a >> 8) & 255) - ((b >> 8) & 255), db = (a & 255) - (b & 255);
        return dr * dr + dg * dg + db * db;
    }

    /**
     * The Tiled tileset. Its tiles may have more pixels than the map grid (sharp on big screens):
     * {@code tilerendersize="grid"} tells Tiled to draw them at the map's tile size, as the game does.
     */
    static String tsx(String name, List<Tile> tiles, int columns, BufferedImage sheet, String imagePath, int tilePx) {
        StringBuilder x = new StringBuilder();
        x.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
        x.append("<!-- Generated by gradlew renderSprites (tools: TilesetBuilder) from the 3D kits; do not edit by hand. -->\n");
        x.append(String.format("<tileset version=\"1.10\" tiledversion=\"1.11.0\" name=\"%s\" tilewidth=\"%d\" tileheight=\"%d\" spacing=\"%d\" margin=\"%d\" tilecount=\"%d\" columns=\"%d\" tilerendersize=\"grid\" fillmode=\"stretch\">%n",
                name, tilePx, tilePx, 2 * EXTRUDE, EXTRUDE, tiles.size(), columns));
        x.append(String.format(" <image source=\"%s\" width=\"%d\" height=\"%d\"/>%n", imagePath, sheet.getWidth(), sheet.getHeight()));
        for (int i = 0; i < tiles.size(); i++) {
            Tile t = tiles.get(i);
            x.append(String.format(" <tile id=\"%d\">%n  <properties>%n", i));
            property(x, "kind", t.kind());
            if (!t.theme().isEmpty()) property(x, "theme", t.theme());
            if (!t.roads().isEmpty()) property(x, "roads", t.roads());
            if (!t.decor().isEmpty()) property(x, "decor", t.decor());
            if (!t.sprite().isEmpty()) property(x, "sprite", t.sprite());
            if (!t.variant().isEmpty()) property(x, "variant", t.variant());
            if (t.kind().equals("plain")) x.append("   <property name=\"buildable\" type=\"bool\" value=\"true\"/>\n");
            x.append("  </properties>\n </tile>\n");
        }
        x.append("</tileset>\n");
        return x.toString();
    }

    private static void property(StringBuilder x, String name, String value) {
        x.append(String.format("   <property name=\"%s\" value=\"%s\"/>%n", name, value));
    }
}
