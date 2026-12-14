package io.github.pkalogerop.towerDefense.ui;

import static io.github.pkalogerop.towerDefense.TowerDefenseGame.MAP_COLS;
import static io.github.pkalogerop.towerDefense.TowerDefenseGame.MAP_ROWS;
import static io.github.pkalogerop.towerDefense.TowerDefenseGame.TILE_SIZE;

import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import io.github.pkalogerop.towerDefense.world.GameWorld;
import io.github.pkalogerop.towerDefense.world.Tower;

/** Popup next to the selected tower: name, level, stats, and Upgrade / Sell buttons. */
public class TowerPanel extends Table {

    /** Gap between the tower's tile edge and the panel. */
    private static final float GAP = 8f;

    private final Label title;
    private final Label stats;
    private final TextButton upgradeButton;
    private final TextButton sellButton;

    /** What the texts currently describe, so they are only rebuilt on change. */
    private Tower shownTower;
    private int shownLevel = -1;

    public TowerPanel(UiSkin skin, Runnable onUpgrade, Runnable onSell) {
        super(skin);
        setBackground("panel");
        UiSkin.blockClicksThrough(this);
        pad(10);
        setVisible(false);

        title = new Label("", skin);
        stats = new Label("", skin, "small");
        upgradeButton = new TextButton("", skin, "small");
        sellButton = new TextButton("", skin, "small");
        upgradeButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                onUpgrade.run();
            }
        });
        sellButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                onSell.run();
            }
        });

        add(title).colspan(2).left().row();
        add(stats).colspan(2).left().padTop(2).padBottom(8).row();
        add(upgradeButton).height(36).fillX().padRight(6);
        add(sellButton).height(36).fillX();
    }

    /**
     * Shows the panel for {@code tower}, or hides it when {@code tower} is null. {@code rightEdge} is where
     * the free map area ends (the shop panel's left edge when it is open), so the popup never hides under it.
     */
    public void update(Tower tower, GameWorld world, float rightEdge) {
        setVisible(tower != null);
        if (tower == null) {
            shownTower = null;
            return;
        }

        if (tower != shownTower || tower.getLevel() != shownLevel) {
            shownTower = tower;
            shownLevel = tower.getLevel();
            title.setText(tower.getType().name() + "   Level " + tower.getLevel());
            stats.setText(TowerText.stats(tower.getType(), tower.getLevel() - 1));
            upgradeButton.setText(tower.isMaxLevel() ? "Max level" : "Upgrade  " + tower.upgradeCost() + "g  [U]");
            sellButton.setText("Sell  +" + tower.sellValue() + "g  [S]");
            pack(); // resize the panel to fit the new texts
        }
        position(tower.getPosition(), rightEdge); // every frame: the shop may slide open or closed
        // || short-circuits: upgradeCost() (which throws at max level) is only called when not maxed.
        upgradeButton.setDisabled(tower.isMaxLevel() || !world.canAfford(tower.upgradeCost()));
    }

    /** To the right of the tower, or to its left if there is no room; vertically centred, kept inside the map. */
    private void position(Vector2 towerCentre, float rightEdge) {
        float half = TILE_SIZE / 2f;
        float x = towerCentre.x + half + GAP;
        if (x + getWidth() > Math.min(rightEdge, MAP_COLS * TILE_SIZE)) x = towerCentre.x - half - GAP - getWidth();
        float y = MathUtils.clamp(towerCentre.y - getHeight() / 2, 0, MAP_ROWS * TILE_SIZE - getHeight());
        setPosition(x, y);
    }
}
