package io.github.pkalogerop.towerDefense.effects;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer.ShapeType;
import com.badlogic.gdx.math.MathUtils;
import io.github.pkalogerop.towerDefense.art.Palette;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Short-lived lightning bolts through a list of points (Tesla chains), drawn with the ShapeRenderer.
 *
 * <p>Each straight segment between two points is split into a few pieces whose middle points are pushed
 * sideways at random. The offsets are re-rolled every frame, so the bolt crackles instead of sitting still.
 * Two passes give it a glow: a wide translucent cyan line, then a thin white core on top.
 */
public class Lightning {

    private static final float DURATION = 0.15f;
    /** Pieces per segment, and how far (world units) a middle point may be pushed sideways. */
    private static final int PIECES = 5;
    private static final float JITTER = 7f;

    private static final class Bolt {
        final float[] points; // x0, y0, x1, y1, ...
        float timeLeft = DURATION;

        Bolt(float[] points) {
            this.points = points;
        }
    }

    private final List<Bolt> bolts = new ArrayList<>();
    /** Scratch buffer for one jagged segment, reused every frame (no garbage). */
    private final float[] jagged = new float[(PIECES + 1) * 2];

    /** Adds a bolt through {@code points} (x0, y0, x1, y1, ...; at least two points). The array is kept, not copied. */
    public void add(float[] points) {
        if (points.length >= 4) bolts.add(new Bolt(points));
    }

    public void update(float delta) {
        for (Iterator<Bolt> it = bolts.iterator(); it.hasNext(); ) {
            Bolt bolt = it.next();
            bolt.timeLeft -= delta;
            if (bolt.timeLeft <= 0) it.remove();
        }
    }

    public void draw(ShapeRenderer shapes) {
        if (bolts.isEmpty()) return;
        Gdx.gl.glEnable(GL20.GL_BLEND);
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        shapes.begin(ShapeType.Filled);
        for (Bolt bolt : bolts) {
            float fade = bolt.timeLeft / DURATION; // 1 → 0: the bolt fades out
            for (int i = 0; i + 3 < bolt.points.length; i += 2) {
                makeJagged(bolt.points[i], bolt.points[i + 1], bolt.points[i + 2], bolt.points[i + 3]);
                shapes.setColor(Palette.VIOLET.r, Palette.VIOLET.g, Palette.VIOLET.b, 0.45f * fade); // glow: the Tesla's violet
                drawPolyline(shapes, 6f);
                shapes.setColor(0.97f, 0.96f, 1f, fade);                                           // white-hot core
                drawPolyline(shapes, 2f);
            }
        }
        shapes.end();
        Gdx.gl.glDisable(GL20.GL_BLEND);
    }

    /** Fills {@link #jagged} with the segment from (x1,y1) to (x2,y2), its middle points pushed sideways at random. */
    private void makeJagged(float x1, float y1, float x2, float y2) {
        float dx = x2 - x1, dy = y2 - y1;
        float len = (float) Math.sqrt(dx * dx + dy * dy);
        float nx = len > 0 ? -dy / len : 0, ny = len > 0 ? dx / len : 0; // unit normal: "sideways"
        for (int k = 0; k <= PIECES; k++) {
            float t = (float) k / PIECES;
            float offset = (k == 0 || k == PIECES) ? 0 : MathUtils.random(-JITTER, JITTER); // ends stay on the enemies
            jagged[k * 2] = x1 + dx * t + nx * offset;
            jagged[k * 2 + 1] = y1 + dy * t + ny * offset;
        }
    }

    private void drawPolyline(ShapeRenderer shapes, float width) {
        for (int k = 0; k < PIECES; k++) {
            shapes.rectLine(jagged[k * 2], jagged[k * 2 + 1], jagged[k * 2 + 2], jagged[k * 2 + 3], width);
        }
    }
}
