package io.github.pkalogerop.towerDefense.tools.maps;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.imageio.ImageIO;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.Element;

/**
 * Small pictures of every map (ground, roads and decorations, seen from above) for the level select cards:
 * {@code <out>/<map name>.png}, e.g. previews/level7.png. They go into the sprite atlas like any other image.
 *
 * <p>Command line: {@code <meadow.tsx> <out folder> <width px> <map.tmx>...}; the height is half the width
 * (maps are 20 x 10 tiles).
 */
public final class MapPreviews {

    private MapPreviews() {
    }

    public static void main(String[] args) throws Exception {
        Path tsx = Path.of(args[0]), out = Path.of(args[1]);
        int width = Integer.parseInt(args[2]);
        Tileset tiles = Tileset.read(tsx);
        Files.createDirectories(out);
        for (int i = 3; i < args.length; i++) {
            Path map = Path.of(args[i]);
            String xml = Files.readString(map);
            String name = map.getFileName().toString().replace(".tmx", "");
            ImageIO.write(preview(xml, tiles, width), "png", out.resolve(name + ".png").toFile());
        }
        System.out.printf("Previews: %d maps -> %s%n", args.length - 3, out);
    }

    /** The tileset image and how its tiles are laid out in it (Tiled's margin and spacing). */
    record Tileset(BufferedImage image, int tile, int margin, int spacing, int columns) {

        static Tileset read(Path tsx) throws Exception {
            Element ts = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(tsx.toFile()).getDocumentElement();
            Element img = (Element) ts.getElementsByTagName("image").item(0);
            BufferedImage image = ImageIO.read(tsx.resolveSibling(img.getAttribute("source")).toFile());
            return new Tileset(image, Integer.parseInt(ts.getAttribute("tilewidth")), num(ts, "margin"), num(ts, "spacing"),
                    Integer.parseInt(ts.getAttribute("columns")));
        }

        private static int num(Element e, String attr) {
            return e.hasAttribute(attr) ? Integer.parseInt(e.getAttribute(attr)) : 0;
        }

        /** The picture of tile {@code gid} (firstgid 1). */
        BufferedImage tile(int gid) {
            int id = gid - 1;
            return image.getSubimage(margin + (id % columns) * (tile + spacing), margin + (id / columns) * (tile + spacing), tile, tile);
        }
    }

    /** The map drawn {@code width} pixels wide: ground first, then decorations on top. */
    static BufferedImage preview(String xml, Tileset tiles, int width) {
        int cell = width / MapConverter.COLS;
        BufferedImage out = new BufferedImage(cell * MapConverter.COLS, cell * MapConverter.ROWS, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        for (String layer : new String[] {"ground", "decor"}) {
            if (!MapConverter.hasLayer(xml, layer)) continue;
            int[][] gids = MapConverter.layer(xml, layer);
            for (int r = 0; r < MapConverter.ROWS; r++) {
                for (int c = 0; c < MapConverter.COLS; c++) {
                    if (gids[r][c] != 0) g.drawImage(tiles.tile(gids[r][c]), c * cell, r * cell, cell, cell, null);
                }
            }
        }
        g.dispose();
        return out;
    }
}
