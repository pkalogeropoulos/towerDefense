package io.github.pkalogerop.towerDefense.tools.sprites;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SpriteRendererTest {

    /** A unit cube (1 tile wide, 1 high) centred on the origin, standing on the ground, in one solid colour. */
    private static final List<String> CUBE = List.of(
            "v -0.5 0 -0.5", "v 0.5 0 -0.5", "v 0.5 0 0.5", "v -0.5 0 0.5",
            "v -0.5 1 -0.5", "v 0.5 1 -0.5", "v 0.5 1 0.5", "v -0.5 1 0.5",
            "vt 0.5 0.5",
            "f 1/1 2/1 3/1 4/1", "f 5/1 8/1 7/1 6/1",                 // bottom, top (quads -> 2 triangles each)
            "f 1/1 5/1 6/1 2/1", "f 2/1 6/1 7/1 3/1", "f 3/1 7/1 8/1 4/1", "f 4/1 8/1 5/1 1/1");

    private static Colormap solid(int rgb) {
        BufferedImage img = new BufferedImage(512, 512, BufferedImage.TYPE_INT_RGB);
        for (int y = 0; y < 512; y++) {
            for (int x = 0; x < 512; x++) img.setRGB(x, y, rgb);
        }
        return Colormap.of(img);
    }

    /** No outline, lines or shadow: just the shaded model. */
    private static Style plain(float pitch) {
        return Style.fromJson(new JsonReader().parse(
                "{pitchDeg: " + pitch + ", outlineWidth: 0, lineWidth: 0, shadowAlpha: 0, supersample: 2}"),
                Style.DEFAULT);
    }

    @Test
    void polygonsBecomeTrianglesAndTheTopIsTheHighestPoint() {
        ObjModel cube = ObjModel.parse(CUBE);
        assertEquals(12, cube.triangles().size(), "6 quads = 12 triangles");
        assertEquals(1f, cube.top(), 1e-6);
    }

    @Test
    void seenStraightDownACubeFillsExactlyOneTile() {
        Rasterizer.Part part = new Rasterizer.Part(ObjModel.parse(CUBE), 0, solid(0xFF8040));
        BufferedImage img = Finisher.finish(Rasterizer.render(List.of(part), 0, plain(0), 128, 128, 64, 64),
                plain(0), false, false);
        int opaque = 0;
        for (int y = 0; y < 128; y++) {
            for (int x = 0; x < 128; x++) if ((img.getRGB(x, y) >>> 24) > 127) opaque++;
        }
        assertEquals(64 * 64, opaque, 64 * 2, "one 64 x 64 tile, give or take the anti-aliased rim");
        assertEquals(0, img.getRGB(10, 10) >>> 24, "nothing outside the tile");
    }

    @Test
    void tiltingTheCameraShowsTheFrontWallBelowTheTopInADarkerShade() {
        Rasterizer.Part part = new Rasterizer.Part(ObjModel.parse(CUBE), 0, solid(0xFFFFFF));
        Style tilted = plain(40);
        BufferedImage img = Finisher.finish(Rasterizer.render(List.of(part), 0, tilted, 128, 160, 64, 48),
                tilted, false, false);
        int top = luminance(img.getRGB(64, 50)), front = luminance(img.getRGB(64, 120));
        assertTrue((img.getRGB(64, 120) >>> 24) == 255, "the front wall is visible below the top");
        assertTrue(top > front, "lit from above: top " + top + " brighter than front " + front);
    }

    @Test
    void celShadingStepsAtTheBands() {
        Style s = Style.DEFAULT; // bands 0.35 / 0.75 -> 0.62, 0.83, 1
        assertEquals(0.62f, Rasterizer.celShade(s, 0.1f));
        assertEquals(0.83f, Rasterizer.celShade(s, 0.5f));
        assertEquals(1f, Rasterizer.celShade(s, 0.9f));
    }

    @Test
    void aReplacedSwatchKeepsItsGradientInTheNewColour() {
        BufferedImage img = new BufferedImage(512, 512, BufferedImage.TYPE_INT_RGB);
        for (int y = 0; y < 512; y++) {
            int grey = 100 + (y % 128) / 2; // every swatch: a top-to-bottom gradient
            for (int x = 0; x < 512; x++) img.setRGB(x, y, grey << 16 | grey << 8 | grey);
        }
        Colormap map = Colormap.recoloured(img, Map.of("2,1", 0x00FF00), 0, 1, 1);
        int top = map.image().getRGB(70, 128) & 0xFFFFFF, bottom = map.image().getRGB(70, 255) & 0xFFFFFF;
        assertEquals(0, (top >> 16) & 255, "pure green: no red");
        assertTrue((bottom >> 8 & 255) > (top >> 8 & 255), "still lighter at the bottom, like the original");
        assertEquals(img.getRGB(10, 10), map.image().getRGB(10, 10), "other swatches unchanged");
    }

    @Test
    void stylesBuildOnTheirBaseAndCheckTheBands() {
        Map<String, Style> styles = SpriteRenderer.readStyles(new JsonReader().parse(
                "{a: {pitchDeg: 30, outlineColor: \"#112233\"}, b: {base: a, pitchDeg: 0}}"));
        assertEquals(30f, styles.get("a").pitchDeg());
        assertEquals(0f, styles.get("b").pitchDeg());
        assertEquals(0xFF112233, styles.get("b").outlineColor(), "inherited from a");
        assertThrows(IllegalArgumentException.class, () -> SpriteRenderer.readStyles(
                new JsonReader().parse("{a: {bands: [0.5], bandLight: [1]}}")));
        assertThrows(IllegalArgumentException.class, () -> SpriteRenderer.readStyles(
                new JsonReader().parse("{b: {base: missing}}")));
    }

    @Test
    void flatColouredMaterialsUseTheirOwnColourOrTheStylesReplacement() {
        Map<String, ObjModel.Material> materials = ObjModel.parseMaterials(List.of(
                "newmtl paint", "Kd 1 0 0", "", "newmtl atlas", "Kd 1 1 1", "map_Kd Textures/colormap.png"));
        assertEquals(0xFF0000, materials.get("paint").color());
        assertTrue(materials.get("atlas").textured());

        List<String> lines = new ArrayList<>(List.of("usemtl paint"));
        lines.addAll(CUBE);
        ObjModel red = new ObjModel(ObjModel.parse(lines).triangles(), materials);
        Style top = plain(0);
        int own = centre(new Rasterizer.Part(red, 0, solid(0x00FF00)), top);
        assertTrue(((own >> 16) & 255) > 150 && ((own >> 8) & 255) < 40, "red from Kd, not the colormap's green");
        int replaced = centre(new Rasterizer.Part(red, 0, solid(0), Map.of("paint", 0x0000FF), 1, 0, 0, 0, 0, 0), top);
        assertTrue((replaced & 255) > 150 && ((replaced >> 16) & 255) < 40, "the style turned paint blue");
    }

    @Test
    void partsCanBeCentredAndScaled() {
        List<String> offCentre = new ArrayList<>();
        for (String line : CUBE) {
            if (!line.startsWith("v ")) {
                offCentre.add(line);
                continue;
            }
            String[] v = line.split(" "); // the cube moved 2 tiles to the right, like kits that build off-centre
            offCentre.add("v " + (Float.parseFloat(v[1]) + 2) + " " + v[2] + " " + v[3]);
        }
        ObjModel model = ObjModel.parse(offCentre);
        float[] b = model.footprint();
        Rasterizer.Part part = new Rasterizer.Part(model, 0, solid(0xFFFFFF), Map.of(), 0.5f, 0,
                0, 0, (b[0] + b[1]) / 2, (b[2] + b[3]) / 2);
        Style top = plain(0);
        BufferedImage img = Finisher.finish(Rasterizer.render(List.of(part), 0, top, 128, 128, 64, 64), top, false, false);
        int opaque = 0;
        for (int y = 0; y < 128; y++) {
            for (int x = 0; x < 128; x++) if ((img.getRGB(x, y) >>> 24) > 127) opaque++;
        }
        assertEquals(32 * 32, opaque, 32 * 2, "half size: a 32 x 32 square");
        assertEquals(255, img.getRGB(64, 64) >>> 24, "back in the middle of the image");
    }

    @Test
    void aJobRendersEveryAngleReplacesOldFilesAndDescribesEachSprite(@TempDir Path root) throws IOException {
        Path models = Files.createDirectories(root.resolve("models"));
        Files.write(models.resolve("cube.obj"), CUBE);
        ImageIO.write(new BufferedImage(512, 512, BufferedImage.TYPE_INT_RGB), "png",
                models.resolve("colormap.png").toFile());
        Path out = Files.createDirectories(root.resolve("out"));
        Files.write(out.resolve("stale.png"), new byte[] {1});
        JsonValue job = new JsonReader().parse("""
                { kits: { k: { models: models, colormap: colormap.png } },
                  output: out, style: s, styles: { s: { pitchDeg: 30, supersample: 1 } },
                  palettes: { warm: { materials: { x: "#ff0000" } } },
                  stacks: { two: [ cube, cube ] },
                  sprites: [
                    { name: tower, palette: warm, size: [64, 160], anchor: [32, 32], parts: [ "@two" ] },
                    { name: head, size: [64, 64], rotations: 4, parts: [ { model: "k:cube", scale: 0.5 } ] }
                  ] }""");
        SpriteRenderer renderer = new SpriteRenderer(job, root);
        String manifest = renderer.renderAll(renderer.styles().get("s"), out);

        assertTrue(Files.exists(out.resolve("tower.png")));
        for (int i = 0; i < 4; i++) assertTrue(Files.exists(out.resolve(String.format("head_%02d.png", i))));
        assertTrue(Files.notExists(out.resolve("stale.png")), "old PNGs are removed");

        JsonValue m = new JsonReader().parse(manifest);
        assertEquals(4, m.get("head").getInt("frames"));
        assertEquals(1, m.get("tower").getInt("frames"));
        assertEquals(32f, m.get("tower").getFloat("originY"));
        // Two stacked cubes are 2 units high; seen at 30 degrees that is 2 * sin(30) * 64 = 64 pixels up.
        assertEquals(64f, m.get("tower").getFloat("top"), 0.2f);
        assertEquals(30f, m.get("tower").getFloat("pitch"));
    }

    @Test
    void theMuzzleIsTheEndOfTheBarrelAboveTheBasePlate() {
        // A 40 x 40 head, origin (20, 10): a wide base plate low down, a barrel reaching further right higher up.
        BufferedImage head = new BufferedImage(40, 40, BufferedImage.TYPE_INT_ARGB);
        java.awt.Graphics2D g = head.createGraphics();
        g.setColor(java.awt.Color.GRAY);
        g.fillRect(2, 26, 36, 6);  // plate: rows 26-31 (5-10 px above the bottom), reaching x = 37
        g.setColor(java.awt.Color.DARK_GRAY);
        g.fillRect(20, 14, 14, 4); // barrel: rows 14-17, reaching x = 33
        g.dispose();
        float[] plate = SpriteRenderer.muzzle(head, 20, 10, Float.NEGATIVE_INFINITY);
        assertEquals(37.5f - 20, plate[0], 1e-4, "without a limit the plate is the rightmost thing");
        float[] barrel = SpriteRenderer.muzzle(head, 20, 10, 5);
        assertEquals(33.5f - 20, barrel[0], 1e-4, "ignoring the lowest 5 px above the origin finds the barrel");
        assertEquals((39 - 15.5f) - 10, barrel[1], 1e-4, "at the barrel's middle row, measured up from the origin");
    }

    @Test
    void tiltingLaysAStackedModelOnItsSide() {
        // Two cubes stacked: 1 wide, 2 tall. Seen straight down, upright it covers 1 x 1 tile; tipped forward
        // 90 degrees it lies along the screen (forward = down the screen at yaw 0): 1 wide, 2 long.
        ObjModel cube = ObjModel.parse(CUBE);
        Colormap c = solid(0xFFFFFF);
        Style top = plain(0);
        List<Rasterizer.Part> upright = List.of(new Rasterizer.Part(cube, 0, c), new Rasterizer.Part(cube, 1, c));
        List<Rasterizer.Part> lying = List.of(
                new Rasterizer.Part(cube, 0, c, Map.of(), 1, 0, 0, 0, 0, 0, 90),
                new Rasterizer.Part(cube, 1, c, Map.of(), 1, 0, 0, 0, 0, 0, 90));
        assertEquals(64 * 64, opaque(Finisher.finish(Rasterizer.render(upright, 0, top, 256, 256, 128, 128), top, false, false)), 200);
        BufferedImage img = Finisher.finish(Rasterizer.render(lying, 0, top, 256, 256, 128, 128), top, false, false);
        assertEquals(64 * 128, opaque(img), 300, "twice as long");
        assertEquals(255, img.getRGB(128, 128 + 100) >>> 24, "reaching down the screen (forward)");
        assertEquals(0, img.getRGB(128, 128 - 50) >>> 24, "not up");
    }

    private static int opaque(BufferedImage img) {
        int n = 0;
        for (int y = 0; y < img.getHeight(); y++) {
            for (int x = 0; x < img.getWidth(); x++) if ((img.getRGB(x, y) >>> 24) > 127) n++;
        }
        return n;
    }

    private static int centre(Rasterizer.Part part, Style style) {
        return Finisher.finish(Rasterizer.render(List.of(part), 0, style, 128, 128, 64, 64), style, false, false)
                .getRGB(64, 64) & 0xFFFFFF;
    }

    private static int luminance(int argb) {
        return (int) Colormap.luminance(argb & 0xFFFFFF);
    }
}
