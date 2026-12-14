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
import io.github.pkalogerop.towerDefense.world.TowerType;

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

    /** Shows the panel for {@code tower}, or hides it when {@code tower} is null. */
    public void update(Tower tower, GameWorld world) {
        setVisible(tower != null);
        if (tower == null) {
            shownTower = null;
            return;
        }

        if (tower != shownTower || tower.getLevel() != shownLevel) {
            shownTower = tower;
            shownLevel = tower.getLevel();
            title.setText(tower.getType().name() + "   Level " + tower.getLevel());
            stats.setText(describe(tower));
            upgradeButton.setText(tower.isMaxLevel() ? "Max level" : "Upgrade  " + tower.upgradeCost() + "g  [U]");
            sellButton.setText("Sell  +" + tower.sellValue() + "g  [S]");
            pack(); // resize the panel to fit the new texts
            position(tower.getPosition());
        }
        // || short-circuits: upgradeCost() (which throws at max level) is only called when not maxed.
        upgradeButton.setDisabled(tower.isMaxLevel() || !world.canAfford(tower.upgradeCost()));
    }

    /** "Damage 10.0   Rate 0.6/s   Range 3.00" plus a second line for special effects, if any. */
    private static String describe(Tower tower) {
        StringBuilder text = new StringBuilder(String.format("Damage %.1f   Rate %.1f/s   Range %.2f",
                tower.damage(), tower.fireRate(), tower.range() / TILE_SIZE));
        TowerType.Level level = tower.getType().levels().get(tower.getLevel() - 1);
        StringBuilder extra = new StringBuilder();
        if (level.splashRadius() > 0) extra.append(String.format("Splash %.2f   ", level.splashRadius() / TILE_SIZE));
        if (level.slowFactor() < 1f) {
            extra.append(String.format("Slow %d%% for %.0fs   ", Math.round((1 - level.slowFactor()) * 100), level.slowSeconds()));
        }
        if (level.knockback() > 0) extra.append(String.format("Push back %.1f tiles   ", level.knockback() / TILE_SIZE));
        if (level.chainCount() > 1) extra.append(String.format("Chain: %d enemies   ", level.chainCount()));
        if (level.snareSeconds() > 0) extra.append(String.format("Snare %.1fs   ", level.snareSeconds()));
        if (tower.getType().targetsAir()) extra.append(tower.getType().targetsGround() ? "Hits air" : "Air only");
        if (extra.length() > 0) text.append('\n').append(extra.toString().trim());
        return text.toString();
    }

    /** To the right of the tower, or to its left if there is no room; vertically centred, kept inside the map. */
    private void position(Vector2 towerCentre) {
        float half = TILE_SIZE / 2f;
        float x = towerCentre.x + half + GAP;
        if (x + getWidth() > MAP_COLS * TILE_SIZE) x = towerCentre.x - half - GAP - getWidth();
        float y = MathUtils.clamp(towerCentre.y - getHeight() / 2, 0, MAP_ROWS * TILE_SIZE - getHeight());
        setPosition(x, y);
    }
}
