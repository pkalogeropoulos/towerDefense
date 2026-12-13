package io.github.pkalogerop.towerDefense.ui;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import io.github.pkalogerop.towerDefense.TowerDefenseGame;
import io.github.pkalogerop.towerDefense.world.GameWorld;

/** Centred result panel shown when the game is won or lost. */
public class GameOverPanel extends Table {

    private final Label title;
    private final Label details;
    private boolean shown;

    public GameOverPanel(UiSkin skin, Runnable onPlayAgain, Runnable onMenu) {
        super(skin);
        setBackground("panel");
        UiSkin.blockClicksThrough(this); // the map below must not react while the game is over
        pad(28, 40, 28, 40);
        setVisible(false);

        title = new Label("", skin, "title");
        details = new Label("", skin);
        TextButton again = new TextButton("Play again  [Enter]", skin);
        TextButton menu = new TextButton("Menu  [Esc]", skin);
        again.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                onPlayAgain.run();
            }
        });
        menu.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                onMenu.run();
            }
        });

        add(title).colspan(2).row();
        add(details).colspan(2).padTop(6).padBottom(24).row();
        add(again).height(50).padRight(12);
        add(menu).height(50);
    }

    /** Shows the panel once the game is over (only builds the texts the first time). */
    public void update(GameWorld world) {
        boolean over = world.getState() == GameWorld.State.WON || world.getState() == GameWorld.State.LOST;
        if (!over || shown) return;
        shown = true;

        boolean won = world.getState() == GameWorld.State.WON;
        title.setText(won ? "VICTORY!" : "GAME OVER");
        title.setColor(won ? UiSkin.GOLD : UiSkin.LIVES);
        details.setText(won
                ? "All " + world.getWaveCount() + " waves cleared with " + world.getLives() + " lives left"
                : "Defeated in wave " + world.getWaveNumber() + " of " + world.getWaveCount());
        pack();
        setPosition((TowerDefenseGame.WORLD_WIDTH - getWidth()) / 2, (TowerDefenseGame.WORLD_HEIGHT - getHeight()) / 2);
        setVisible(true);
    }
}
