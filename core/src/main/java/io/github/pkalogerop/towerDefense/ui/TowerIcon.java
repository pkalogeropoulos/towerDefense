package io.github.pkalogerop.towerDefense.ui;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.scenes.scene2d.ui.Widget;
import io.github.pkalogerop.towerDefense.world.TowerType;

/**
 * A tower picture for the UI: its base with the head on top, pointing up, drawn exactly like in the game
 * (the head's pivot, {@link TowerType#headPivotY()}, sits on the base centre). Scales to the widget size.
 *
 * <p>A {@link Widget} rather than an Image of each sprite: one actor that draws two regions keeps the head
 * placement logic in one place and gives Tables a preferred size to lay out.
 */
public class TowerIcon extends Widget {

    /** Sprites are 64x64 pixels. */
    private static final float SPRITE_SIZE = 64f;

    private final TextureRegion base;
    private final TextureRegion head;
    private final float pivotY;
    private final float size;

    public TowerIcon(TowerType type, TextureRegion base, TextureRegion head, float size) {
        this.base = base;
        this.head = head;
        this.pivotY = type.headPivotY();
        this.size = size;
    }

    @Override
    public float getPrefWidth() {
        return size;
    }

    @Override
    public float getPrefHeight() {
        return size;
    }

    @Override
    public void draw(Batch batch, float parentAlpha) {
        Color c = getColor(); // tinted when the card is disabled
        batch.setColor(c.r, c.g, c.b, c.a * parentAlpha);
        float scale = getWidth() / SPRITE_SIZE;
        float cx = getX() + getWidth() / 2f, cy = getY() + getHeight() / 2f;
        batch.draw(base, cx - base.getRegionWidth() * scale / 2f, cy - base.getRegionHeight() * scale / 2f,
                base.getRegionWidth() * scale, base.getRegionHeight() * scale);
        batch.draw(head, cx - head.getRegionWidth() * scale / 2f, cy - pivotY * scale,
                head.getRegionWidth() * scale, head.getRegionHeight() * scale);
        batch.setColor(Color.WHITE);
    }
}
