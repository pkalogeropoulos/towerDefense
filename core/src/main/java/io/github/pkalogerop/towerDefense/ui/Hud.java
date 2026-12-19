package io.github.pkalogerop.towerDefense.ui;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.actions.Actions;
import com.badlogic.gdx.scenes.scene2d.ui.Image;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import io.github.pkalogerop.towerDefense.TowerDefenseGame;
import io.github.pkalogerop.towerDefense.world.GameWorld;

/**
 * The top bar: gold / lives / wave on the left; start wave, speed and pause on the right. The tower shop is
 * {@link ShopPanel}, on the right side of the map.
 *
 * <p>It never changes the game itself: buttons call back into the screen (the {@code on...} lambdas), and the
 * screen asks the GameWorld. Each frame the screen calls {@link #update} so the bar shows the current values.
 */
public class Hud extends Table {

    public static final float HEIGHT = TowerDefenseGame.WORLD_HEIGHT - TowerDefenseGame.MAP_ROWS * TowerDefenseGame.TILE_SIZE;

    private final Label goldLabel;
    private final Label livesLabel;
    private final Label waveLabel;
    private final TextButton nextWaveButton;
    private final TextButton speedButton;

    // Last values shown, so labels are only rebuilt when something actually changed (see update()).
    private int shownGold = -1;
    private int shownLives = -1;
    private int shownWave = -1;
    private int shownSpeed = -1;

    public Hud(UiSkin skin, Runnable onNextWave, Runnable onSpeed, Runnable onPause) {
        super(skin);
        setBackground("panel");
        setBounds(0, TowerDefenseGame.MAP_ROWS * TowerDefenseGame.TILE_SIZE, TowerDefenseGame.WORLD_WIDTH, HEIGHT);
        UiSkin.blockClicksThrough(this);
        pad(0, 16, 0, 16);

        goldLabel = new Label("", skin);
        goldLabel.setColor(UiSkin.GOLD);
        livesLabel = new Label("", skin);
        livesLabel.setColor(UiSkin.LIVES);
        waveLabel = new Label("", skin);

        // Left: status. Each number gets room for 4 digits, so the bar doesn't jump when numbers grow.
        add(new Image(skin.getDrawable("icon-coin"))).padRight(8);
        add(goldLabel).width(80).left().padRight(18);
        add(new Image(skin.getDrawable("icon-heart"))).padRight(8);
        add(livesLabel).width(56).left().padRight(18);
        add(waveLabel).minWidth(140).left();
        // Middle: an empty cell that takes all spare width, pushing the rest to the right. Free space for
        // later (e.g. a preview of the next wave).
        add().expandX();

        // Right: wave and menu.
        nextWaveButton = new TextButton("", skin);
        nextWaveButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                onNextWave.run();
            }
        });
        speedButton = new TextButton("", skin, "small");
        speedButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                onSpeed.run();
            }
        });
        TextButton pauseButton = new TextButton("Pause", skin, "small");
        pauseButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                onPause.run();
            }
        });
        add(nextWaveButton).height(48).padRight(10);
        add(speedButton).width(78).height(40).padRight(10);
        add(pauseButton).height(40);
    }

    /**
     * Refreshes the bar from the game state.
     *
     * <p>Labels are only updated when their value changed: setText() re-lays out the text, and doing that
     * 60 times a second for an unchanged number just creates garbage for the collector.
     */
    public void update(GameWorld world, int speed) {
        if (speed != shownSpeed) {
            shownSpeed = speed;
            speedButton.setText(speed + "x  [F]");
        }
        if (world.getGold() != shownGold) {
            shownGold = world.getGold();
            goldLabel.setText(String.valueOf(shownGold));
        }
        if (world.getLives() != shownLives) {
            shownLives = world.getLives();
            livesLabel.setText(String.valueOf(shownLives));
        }
        if (world.getWaveNumber() != shownWave) {
            shownWave = world.getWaveNumber();
            waveLabel.setText("Wave " + shownWave + "/" + world.getWaveCount());
            nextWaveButton.setText(shownWave < world.getWaveCount()
                    ? "Start wave " + (shownWave + 1) + "  [Space]" : "Last wave");
        }

        nextWaveButton.setDisabled(world.getState() != GameWorld.State.BETWEEN_WAVES);
    }

    /** Briefly flashes the lives counter white (an enemy escaped). Scene2D colour actions animate it. */
    public void flashLives() {
        livesLabel.clearActions();
        livesLabel.setColor(Color.WHITE);
        livesLabel.addAction(Actions.color(UiSkin.LIVES, 0.6f));
    }
}
