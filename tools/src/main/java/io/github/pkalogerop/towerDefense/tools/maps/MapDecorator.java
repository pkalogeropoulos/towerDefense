package io.github.pkalogerop.towerDefense.tools.maps;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

/**
 * Sprinkles ground variants (plain ground with flowers, tufts, pebbles...: tileset tiles with a {@code variant}
 * property) over the plain ground of maps, so the meadow isn't one flat colour.
 * <ul>
 *   <li>Only plain ground changes (roads and decorations never do), and variants are plain, buildable ground
 *       too: where you can build stays exactly the same;</li>
 *   <li>about {@link #DENSITY} of the plain tiles get a variant, never the same one as the tile to their left
 *       or above (no visible repeats);</li>
 *   <li>the choice is random but seeded by the map's file name: the same map always looks the same, and running
 *       it again (e.g. after editing a map in Tiled) first resets every variant to plain ground.</li>
 * </ul>
 *
 * <p>Command line: {@code <meadow.tsx> <map.tmx>...}.
 */
public final class MapDecorator {

    /** Share of the plain tiles that get a variant. */
    static final double DENSITY = 0.35;

    /** Per theme: the plain gid and the variant gids. */
    record Ground(Map<String, Integer> plain, Map<String, List<Integer>> variants, Map<Integer, String> themeOf) {
    }

    private MapDecorator() {
    }

    public static void main(String[] args) throws Exception {
        Ground ground = readTileset(Path.of(args[0]));
        for (int i = 1; i < args.length; i++) {
            Path map = Path.of(args[i]);
            String xml = Files.readString(map, StandardCharsets.UTF_8);
            Files.writeString(map, decorate(xml, ground, map.getFileName().toString()), StandardCharsets.UTF_8);
            System.out.println(map.getFileName() + ": decorated");
        }
    }

    static Ground readTileset(Path tsx) throws Exception {
        Document doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(tsx.toFile());
        Map<String, Integer> plain = new HashMap<>();
        Map<String, List<Integer>> variants = new HashMap<>();
        Map<Integer, String> themeOf = new HashMap<>();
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
            if (!"plain".equals(p.get("kind"))) continue;
            String theme = p.get("theme");
            themeOf.put(gid, theme);
            if (p.containsKey("variant")) variants.computeIfAbsent(theme, t -> new ArrayList<>()).add(gid);
            else plain.put(theme, gid);
        }
        return new Ground(plain, variants, themeOf);
    }

    /** The map XML with its plain ground re-sprinkled with variants. */
    static String decorate(String xml, Ground ground, String seedName) {
        int[][] g = MapConverter.layer(xml, "ground");
        Random random = new Random(seedName.hashCode());
        for (int r = 0; r < MapConverter.ROWS; r++) {
            for (int c = 0; c < MapConverter.COLS; c++) {
                String theme = ground.themeOf().get(g[r][c]);
                if (theme == null) continue; // a road
                g[r][c] = ground.plain().get(theme);
                List<Integer> choices = ground.variants().getOrDefault(theme, List.of());
                if (choices.isEmpty() || random.nextDouble() >= DENSITY) continue;
                List<Integer> allowed = new ArrayList<>(choices);
                if (c > 0) allowed.remove(Integer.valueOf(g[r][c - 1]));
                if (r > 0) allowed.remove(Integer.valueOf(g[r - 1][c]));
                if (!allowed.isEmpty()) g[r][c] = allowed.get(random.nextInt(allowed.size()));
            }
        }
        return MapConverter.replaceLayer(xml, "ground", g);
    }
}
