package io.github.pkalogerop.towerDefense.ui;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.scenes.scene2d.ui.Widget;
import io.github.pkalogerop.towerDefense.art.Sprite;

/**
 * A tower picture for the UI: its level-1 body with the head on top, drawn exactly like in the game (the
 * head sits at the body's {@link Sprite#top()}), scaled to fit the widget.
 *
 * <p>A {@link Widget} rather than an Image of each sprite: one actor that draws two sprites keeps the head
 * placement logic in one place and gives Tables a preferred size to lay out.
 */
public class TowerIcon extends Widget {

    /** The head faces down-right, towards the viewer: the most readable angle for a small picture. */
    private static final float HEAD_ANGLE = -45f;
    /** How far the tower's footprint reaches below its ground point, in sprite pixels (the rest is shadow). */
    private static final float FOOTPRINT_BELOW = 24f;

    private final Sprite body;
    private final Sprite head;
    private final float width, height;

    /** @param width,height preferred size: towers are tall, so a taller-than-wide box shows them best */
    public TowerIcon(Sprite body, Sprite head, float width, float height) {
        this.body = body;
        this.head = head;
        this.width = width;
        this.height = height;
    }

    @Override
    public float getPrefWidth() {
        return width;
    }

    @Override
    public float getPrefHeight() {
        return height;
    }

    @Override
    public void draw(Batch batch, float parentAlpha) {
        Color c = getColor(); // tinted when the card is disabled
        batch.setColor(c.r, c.g, c.b, c.a * parentAlpha);
        // The picture's extent around the body's ground point, in sprite pixels: from the footprint up to the
        // top of the head (which sits on the body's top). The images' empty margins are left out.
        float bottom = -FOOTPRINT_BELOW;
        float top = body.top() + head.height() - head.originY();
        float halfWidth = body.width() / 2f;
        float scale = Math.min(getHeight() / (top - bottom), getWidth() / (2 * halfWidth));
        float groundX = getX() + getWidth() / 2f;
        float groundY = getY() + (getHeight() - (top - bottom) * scale) / 2f - bottom * scale;
        body.draw(batch, groundX, groundY, 0f, scale);
        head.draw(batch, groundX, groundY + body.top() * scale, HEAD_ANGLE, scale);
        batch.setColor(Color.WHITE);
    }
}
