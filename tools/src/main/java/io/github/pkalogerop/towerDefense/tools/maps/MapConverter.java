package io.github.pkalogerop.towerDefense.tools.maps;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

/**
 * One-time migration of the level maps from the old Kenney 2D tileset (terrain.tsx) to the meadow tileset
 * (meadow.tsx, built by renderSprites). Paths, size and everything else stay as they are:
 * <ul>
 *   <li><b>roads</b> are rebuilt from the ground paths (polylines whose name doesn't start with "air"): every
 *       tile a path walks through becomes road, joined to the tiles before and after it, and gets the road
 *       piece touching exactly those edges (straight, corner, split, crossing or end). A path entering from
 *       off the map joins its first tile to that edge;</li>
 *   <li><b>theme</b>: maps with the old sand tiles get the sand variant, the others grass;</li>
 *   <li><b>decor</b>: each old bush, plant or rock becomes the matching 3D decoration.</li>
 * </ul>
 * As a safety check the road tiles found from the paths must be exactly the old map's road tiles.
 *
 * <p>Command line: {@code <meadow.tsx> <map.tmx>...}; maps already using meadow.tsx are skipped.
 */
public final class MapConverter {

    static final int COLS = 20, ROWS = 10, TILE = 64;
    static final String OLD_TILESET = "../tiles/terrain.tsx";
    static final String NEW_TILESET = "../tiles/meadow.tsx";
    /** Old Kenney road tiles (grass maps, sand maps) and the gid that only sand maps use for plain ground. */
    static final int OLD_ROAD_GRASS = 94, OLD_ROAD_SAND = 168, OLD_PLAIN_SAND = 194;
    /** Old decoration gids to the new decoration kinds (tileset property "decor"). */
    static final Map<Integer, String> OLD_DECOR = Map.of(
            131, "tree_large", 132, "tree_small", 133, "tree_small", 134, "tree_large",
            135, "crystal", 136, "rocks_small", 137, "rocks_large", 138, "rocks_small");
    /** Bits for the four edges of a tile, in "NESW" order (north = up the screen = the row above). */
    static final int N = 1, E = 2, S = 4, W = 8;

    /** The meadow tileset's gids, by what the converter needs to look up. */
    record Tileset(Map<String, Integer> plain, Map<String, Integer> roads, Map<String, Integer> decor) {

        /** "theme/edges" e.g. "grass/NS". */
        int road(String theme, int mask) {
            Integer gid = roads.get(theme + "/" + edges(mask));
            if (gid == null) throw new IllegalArgumentException("no " + theme + " road piece for edges " + edges(mask));
            return gid;
        }
    }

    private MapConverter() {
    }

    public static void main(String[] args) throws Exception {
        Tileset tileset = readTileset(Path.of(args[0]));
        for (int i = 1; i < args.length; i++) {
            Path map = Path.of(args[i]);
            String xml = Files.readString(map, StandardCharsets.UTF_8);
            if (xml.contains(NEW_TILESET)) {
                System.out.println(map.getFileName() + ": already converted");
                continue;
            }
            Files.writeString(map, convert(xml, tileset), StandardCharsets.UTF_8);
            System.out.println(map.getFileName() + ": converted");
        }
    }

    /** Reads the gids (firstgid 1) of the meadow tileset from its tile properties. */
    static Tileset readTileset(Path tsx) throws Exception {
        Document doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(tsx.toFile());
        Map<String, Integer> plain = new HashMap<>(), roads = new HashMap<>(), decor = new HashMap<>();
        NodeList tiles = doc.getElementsByTagName("tile");
        for (int i = 0; i < tiles.getLength(); i++) {
            Element tile = (Element) tiles.item(i);
            int gid = Integer.parseInt(tile.getAttribute("id")) + 1;
            Map<String, String> p = new HashMap<>();
            NodeList props = tile.getElementsByTagName("property");
            for (int j = 0; j < props.getLength(); j++) {
                Element e = (Element) props.item(j);
                p.put(e.getAttribute("name"), e.getAttribute("value"));
            }
            switch (p.getOrDefault("kind", "")) {
                case "plain" -> {
                    if (!p.containsKey("variant")) plain.put(p.get("theme"), gid); // variants: see MapDecorator
                }
                case "road" -> roads.put(p.get("theme") + "/" + p.get("roads"), gid);
                case "decor" -> decor.put(p.get("decor"), gid);
                default -> {
                }
            }
        }
        return new Tileset(plain, roads, decor);
    }

    /** The converted map XML. */
    static String convert(String xml, Tileset tileset) throws Exception {
        if (!xml.contains(OLD_TILESET)) throw new IllegalArgumentException("map does not use " + OLD_TILESET);
        int[][] oldGround = layer(xml, "ground");
        int[][] oldDecor = hasLayer(xml, "decor") ? layer(xml, "decor") : new int[ROWS][COLS];
        boolean sand = false;
        for (int[] row : oldGround) for (int g : row) sand |= g == OLD_PLAIN_SAND || g == OLD_ROAD_SAND;
        String theme = sand ? "sand" : "grass";

        int[][] mask = roadMask(groundPaths(xml));
        int[][] ground = new int[ROWS][COLS], decor = new int[ROWS][COLS];
        for (int r = 0; r < ROWS; r++) {
            for (int c = 0; c < COLS; c++) {
                boolean oldRoad = oldGround[r][c] == OLD_ROAD_GRASS || oldGround[r][c] == OLD_ROAD_SAND;
                if (oldRoad != (mask[r][c] != 0)) {
                    throw new IllegalStateException("tile " + c + "," + r + ": the old map " + (oldRoad ? "has" : "has no")
                            + " road there, but the paths say otherwise");
                }
                ground[r][c] = mask[r][c] != 0 ? tileset.road(theme, mask[r][c]) : tileset.plain().get(theme);
                if (oldDecor[r][c] != 0) {
                    String kind = OLD_DECOR.get(oldDecor[r][c]);
                    if (kind == null) throw new IllegalStateException("unknown old decoration gid " + oldDecor[r][c]);
                    decor[r][c] = tileset.decor().get(kind);
                }
            }
        }
        String out = xml.replace(OLD_TILESET, NEW_TILESET);
        out = replaceLayer(out, "ground", ground);
        if (hasLayer(xml, "decor")) out = replaceLayer(out, "decor", decor);
        return out;
    }

    /** The ground paths as tile coordinates (rows from the TOP, as in Tiled), in walking order. */
    static List<List<int[]>> groundPaths(String xml) throws Exception {
        Document doc = DocumentBuilderFactory.newInstance().newDocumentBuilder()
                .parse(new java.io.ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)));
        List<List<int[]>> paths = new ArrayList<>();
        NodeList objects = doc.getElementsByTagName("object");
        for (int i = 0; i < objects.getLength(); i++) {
            Element o = (Element) objects.item(i);
            if (o.getAttribute("name").startsWith("air")) continue; // flight lanes have no road
            NodeList lines = o.getElementsByTagName("polyline");
            if (lines.getLength() == 0) continue;
            float ox = num(o.getAttribute("x")), oy = num(o.getAttribute("y"));
            List<int[]> points = new ArrayList<>();
            for (String pt : ((Element) lines.item(0)).getAttribute("points").trim().split("\\s+")) {
                String[] xy = pt.split(",");
                points.add(new int[] {Math.floorDiv((int) (ox + num(xy[0])), TILE), Math.floorDiv((int) (oy + num(xy[1])), TILE)});
            }
            paths.add(points);
        }
        return paths;
    }

    /**
     * For every tile, the edges (N/E/S/W bits) through which a ground path enters or leaves it; 0 = no road.
     * Paths run straight between their points, from tile centre to tile centre.
     */
    static int[][] roadMask(List<List<int[]>> paths) {
        int[][] mask = new int[ROWS][COLS];
        for (List<int[]> path : paths) {
            for (int i = 0; i + 1 < path.size(); i++) {
                int c = path.get(i)[0], r = path.get(i)[1], c2 = path.get(i + 1)[0], r2 = path.get(i + 1)[1];
                if (c != c2 && r != r2) throw new IllegalArgumentException("road segments must be straight: " + c + "," + r + " -> " + c2 + "," + r2);
                while (c != c2 || r != r2) {
                    int nc = c + Integer.signum(c2 - c), nr = r + Integer.signum(r2 - r);
                    connect(mask, c, r, nc, nr);
                    c = nc;
                    r = nr;
                }
            }
        }
        return mask;
    }

    /** Joins two neighbouring tiles (either may be off the map: then only the other gets the edge). */
    private static void connect(int[][] mask, int c, int r, int nc, int nr) {
        int there = nc > c ? E : nc < c ? W : nr > r ? S : N;
        int back = there == E ? W : there == W ? E : there == S ? N : S;
        if (inside(c, r)) mask[r][c] |= there;
        if (inside(nc, nr)) mask[nr][nc] |= back;
    }

    private static boolean inside(int c, int r) {
        return c >= 0 && c < COLS && r >= 0 && r < ROWS;
    }

    /** "NESW" letters of a mask, in that order. */
    static String edges(int mask) {
        StringBuilder s = new StringBuilder();
        if ((mask & N) != 0) s.append('N');
        if ((mask & E) != 0) s.append('E');
        if ((mask & S) != 0) s.append('S');
        if ((mask & W) != 0) s.append('W');
        return s.toString();
    }

    private static final Pattern LAYER = Pattern.compile(
            "(<layer[^>]*name=\"(\\w+)\"[^>]*>\\s*<data encoding=\"csv\">)(.*?)(</data>)", Pattern.DOTALL);

    static boolean hasLayer(String xml, String name) {
        Matcher m = LAYER.matcher(xml);
        while (m.find()) if (m.group(2).equals(name)) return true;
        return false;
    }

    /** A CSV tile layer as [row][col], rows from the top. */
    static int[][] layer(String xml, String name) {
        Matcher m = LAYER.matcher(xml);
        while (m.find()) {
            if (!m.group(2).equals(name)) continue;
            String[] cells = m.group(3).replace("\n", "").replace("\r", "").trim().split(",");
            int[][] grid = new int[ROWS][COLS];
            for (int i = 0; i < ROWS * COLS; i++) grid[i / COLS][i % COLS] = Integer.parseInt(cells[i].trim());
            return grid;
        }
        throw new IllegalArgumentException("no tile layer '" + name + "'");
    }

    static String replaceLayer(String xml, String name, int[][] grid) {
        Matcher m = LAYER.matcher(xml);
        while (m.find()) {
            if (!m.group(2).equals(name)) continue;
            StringBuilder csv = new StringBuilder("\n");
            for (int r = 0; r < ROWS; r++) {
                for (int c = 0; c < COLS; c++) {
                    csv.append(grid[r][c]);
                    if (r < ROWS - 1 || c < COLS - 1) csv.append(',');
                }
                csv.append('\n');
            }
            return xml.substring(0, m.start(3)) + csv + xml.substring(m.end(3));
        }
        throw new IllegalArgumentException("no tile layer '" + name + "'");
    }

    private static float num(String s) {
        return s == null || s.isEmpty() ? 0 : Float.parseFloat(s);
    }

    /** For tests: converts and returns the new ground grid. */
    static int[][] convertedGround(String xml, Tileset tileset) throws Exception {
        return layer(convert(xml, tileset), "ground");
    }
}
