package io.github.pkalogerop.towerDefense.ui;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.actions.Actions;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import io.github.pkalogerop.towerDefense.TowerDefenseGame;
import io.github.pkalogerop.towerDefense.world.GameWorld;
import io.github.pkalogerop.towerDefense.world.TowerType;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * The top bar: gold / lives / wave on the left, the tower shop in the middle, wave, speed and pause on the right.
 *
 * <p>It never changes the game itself: buttons call back into the screen (the {@code on...} lambdas), and the
 * screen asks the GameWorld. Each frame the screen calls {@link #update} so the bar shows the current values.
 */
public class Hud extends Table {

    public static final float HEIGHT = TowerDefenseGame.WORLD_HEIGHT - TowerDefenseGame.MAP_ROWS * TowerDefenseGame.TILE_SIZE;
    /** Fits "Start wave 10" in the small font. */
    private static final float NEXT_WAVE_WIDTH = 130f;

    private final Label goldLabel;
    private final Label livesLabel;
    private final Label waveLabel;
    private final Map<TowerType, TextButton> shopButtons = new LinkedHashMap<>();
    private final TextButton nextWaveButton;
    private final TextButton speedButton;

    // Last values shown, so labels are only rebuilt when something actually changed (see update()).
    private int shownGold = -1;
    private int shownLives = -1;
    private int shownWave = -1;
    private int shownSpeed = -1;

    public Hud(UiSkin skin, List<TowerType> towerTypes, Consumer<TowerType> onShop, Runnable onNextWave,
               Runnable onSpeed, Runnable onPause) {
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

        // Left: status.
        add(goldLabel).width(100).left();
        add(livesLabel).width(85).left();
        add(waveLabel).width(90).left();
        add().expandX(); // empty cell that takes all spare width: pushes the shop to the middle

        // Middle: one toggle button per tower type, with its price and keyboard shortcut.
        int key = 1;
        for (TowerType type : towerTypes) {
            // Two short lines ("Rocket" / "150g [3]") so seven towers fit in the bar.
            TextButton button = new TextButton(type.name() + "\n" + type.buildCost() + "g  [" + key++ + "]", skin, "toggle-small");
            button.pad(2, 10, 2, 10);
            button.setProgrammaticChangeEvents(false); // setChecked() from update() must not fire the listener
            button.addListener(new ChangeListener() {
                @Override
                public void changed(ChangeEvent event, Actor actor) {
                    onShop.accept(type);
                }
            });
            shopButtons.put(type, button);
            add(button).height(52).padRight(6);
        }
        add().expandX();

        // Right: wave and menu.
        // Small font on two lines ("Start wave 2" / "[Space]"), fixed width: the bar is shared with 7 shop buttons.
        nextWaveButton = new TextButton("", skin, "small");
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
        add(nextWaveButton).width(NEXT_WAVE_WIDTH).height(52).padRight(10);
        add(speedButton).width(78).height(40).padRight(10);
        add(pauseButton).height(40);
    }

    /**
     * Refreshes the bar from the game state.
     *
     * <p>Labels are only updated when their value changed: setText() re-lays out the text, and doing that
     * 60 times a second for an unchanged number just creates garbage for the collector.
     */
    public void update(GameWorld world, TowerType buildType, int speed) {
        if (speed != shownSpeed) {
            shownSpeed = speed;
            speedButton.setText(speed + "x  [F]");
        }
        if (world.getGold() != shownGold) {
            shownGold = world.getGold();
            goldLabel.setText("Gold " + shownGold);
        }
        if (world.getLives() != shownLives) {
            shownLives = world.getLives();
            livesLabel.setText("Lives " + shownLives);
        }
        if (world.getWaveNumber() != shownWave) {
            shownWave = world.getWaveNumber();
            waveLabel.setText("Wave " + shownWave + "/" + world.getWaveCount());
            nextWaveButton.setText(shownWave < world.getWaveCount()
                    ? "Start wave " + (shownWave + 1) + "\n[Space]" : "Last wave");
        }

        boolean over = world.getState() == GameWorld.State.WON || world.getState() == GameWorld.State.LOST;
        for (Map.Entry<TowerType, TextButton> entry : shopButtons.entrySet()) {
            TowerType type = entry.getKey();
            TextButton button = entry.getValue();
            button.setDisabled(over || !world.canAfford(type.buildCost()));
            button.setChecked(type == buildType); // highlighted while in build mode for this type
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
