package io.github.pkalogerop.towerDefense.art;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.badlogic.gdx.graphics.g2d.TextureRegion;
import org.junit.jupiter.api.Test;

class SpriteManifestTest {

    private static final String JSON = """
            {
              "gun_body_1": { "width": 64, "height": 144, "originX": 32.0, "originY": 32.0, "frames": 1, "top": 38.5, "pitch": 35.0 },
              "gun_head": { "width": 72, "height": 72, "originX": 36.0, "originY": 28.0, "frames": 32, "top": 24.3, "pitch": 35.0, "muzzleX": 25.5, "muzzleY": 15.0, "texelsPerUnit": 2 }
            }
            """;

    @Test
    void readsEverySpriteTheRendererDescribed() {
        SpriteManifest m = SpriteManifest.parse(JSON);
        SpriteManifest.Entry body = m.get("gun_body_1");
        assertEquals(144, body.height());
        assertEquals(32f, body.originY());
        assertEquals(38.5f, body.top());
        assertEquals(35f, body.pitch());
        assertEquals(32, m.get("gun_head").frames());
        assertEquals(25.5f, m.get("gun_head").muzzleX());
        assertEquals(15f, m.get("gun_head").muzzleY());
        assertEquals(0f, body.muzzleX(), "not a head: no muzzle");
        assertEquals(2, m.get("gun_head").texelsPerUnit());
        assertEquals(1, body.texelsPerUnit(), "older manifests: one pixel per unit");
        assertNull(m.get("cannon_head"));
        assertFalse(m.has("cannon_head"));
    }

    @Test
    void theNearestRenderedAnglePicksTheFrame() {
        assertEquals(0, SpriteManifest.frameIndex(0f, 32));
        assertEquals(8, SpriteManifest.frameIndex(90f, 32), "a quarter turn of 32 frames");
        assertEquals(8, SpriteManifest.frameIndex(95f, 32), "rounds to the nearest (frames are 11.25 degrees apart)");
        assertEquals(0, SpriteManifest.frameIndex(359f, 32), "wraps around");
        assertEquals(12, SpriteManifest.frameIndex(-90f, 16), "negative angles count clockwise");
        assertEquals(4, SpriteManifest.frameIndex(450f, 16), "more than a full turn");
        assertEquals(0, SpriteManifest.frameIndex(123f, 1), "a single image is used for every angle");
    }

    @Test
    void towerBodiesArePerLevelWhenRenderedThatWay() {
        SpriteManifest m = SpriteManifest.parse(JSON);
        assertEquals("gun_body_1", Sprites.bodyName(m, "gun_body", 1));
        assertEquals("tower_base_x", Sprites.bodyName(m, "tower_base_x", 1), "a body not rendered per level: one image for all levels");
    }

    @Test
    void theMuzzleTurnsWithTheHeadAndShortensUpAndDownTheScreen() {
        Sprite head = new Sprite(new TextureRegion[] {new TextureRegion()}, 36, 28, 0, false, 0, 20, 10, 1);
        com.badlogic.gdx.math.Vector2 m = new com.badlogic.gdx.math.Vector2();
        head.muzzle(0, 0.8f, m);
        assertEquals(20f, m.x, 1e-4f, "facing right: the barrel's full length to the right");
        assertEquals(10f, m.y, 1e-4f, "at the barrel's height");
        head.muzzle(90, 0.8f, m);
        assertEquals(0f, m.x, 1e-4f);
        assertEquals(10f + 20f * 0.8f, m.y, 1e-4f, "facing up the screen: foreshortened by the camera tilt");
        head.muzzle(-90, 0.8f, m);
        assertEquals(10f - 16f, m.y, 1e-4f, "facing the viewer: below the barrel's height");
        assertTrue(head.hasMuzzle());
        assertFalse(new Sprite(new TextureRegion[] {new TextureRegion()}, 0, 0, 0, false, 0).hasMuzzle());
    }

    @Test
    void aDetailedImageIsDrawnAtItsGameSize() {
        // A 144 x 288 pixel image with 2 pixels per unit is a 72 x 144 sprite in the game.
        TextureRegion region = new TextureRegion() { // a stand-in: no texture is needed to know the size
            @Override
            public int getRegionWidth() {
                return 144;
            }

            @Override
            public int getRegionHeight() {
                return 288;
            }
        };
        Sprite sprite = new Sprite(new TextureRegion[] {region}, 36, 28, 40, false, 0, 0, 0, 0.5f);
        assertEquals(72f, sprite.width());
        assertEquals(144f, sprite.height());
        assertEquals(36f, sprite.originX(), "origin and top are already game units");
    }

    @Test
    void aSpriteShowsTheFrameForItsAngle() {
        TextureRegion[] frames = new TextureRegion[4];
        for (int i = 0; i < frames.length; i++) frames[i] = new TextureRegion();
        Sprite sprite = new Sprite(frames, 10, 5, 20, false, 0);
        assertSame(frames[1], sprite.frame(90f));
        assertSame(frames[2], sprite.frame(180f));
        assertSame(frames[3], sprite.frame(-90f));
        assertEquals(20f, sprite.top());
        assertTrue(sprite.frameCount() == 4);
    }
}
