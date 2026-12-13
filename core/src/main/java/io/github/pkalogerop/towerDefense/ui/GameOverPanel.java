package io.github.pkalogerop.towerDefense.ui;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import io.github.pkalogerop.towerDefense.TowerDefenseGame;

/**
 * Result panel, shown when a level ends. After a win: the stars earned and Next level / Retry / Level select.
 * After a loss: Retry / Level select. The screen calls {@link #showWin} or {@link #showLoss} from its game
 * events, and the panel rebuilds its contents for that result.
 */
public class GameOverPanel extends Table {

    private final UiSkin skin;
    private final Runnable onNext;
    private final Runnable onRetry;
    private final Runnable onLevels;

    public GameOverPanel(UiSkin skin, Runnable onNext, Runnable onRetry, Runnable onLevels) {
        super(skin);
        this.skin = skin;
        this.onNext = onNext;
        this.onRetry = onRetry;
        this.onLevels = onLevels;
        setBackground("panel");
        UiSkin.blockClicksThrough(this); // the map below must not react while the game is over
        pad(28, 40, 28, 40);
        setVisible(false);
    }

    public void showWin(String levelName, int stars, int livesLeft, int startingLives, boolean hasNextLevel) {
        clearChildren();
        Label title = new Label("VICTORY!", skin, "title");
        title.setColor(UiSkin.GOLD);
        add(title).row();
        add(new Label(levelName + " cleared", skin)).padTop(4).row();
        add(skin.stars(stars, 3, 46)).padTop(16).row();
        add(new Label(livesLeft + " of " + startingLives + " lives left", skin, "small")).padTop(8).padBottom(24).row();

        Table buttons = new Table();
        if (hasNextLevel) buttons.add(button("Next level  [Enter]", onNext)).height(50).padRight(12);
        buttons.add(button(hasNextLevel ? "Retry" : "Retry  [Enter]", onRetry)).height(50).padRight(12);
        buttons.add(button("Level select  [Esc]", onLevels)).height(50);
        add(buttons);
        open();
    }

    public void showLoss(String levelName, int waveNumber, int waveCount) {
        clearChildren();
        Label title = new Label("GAME OVER", skin, "title");
        title.setColor(UiSkin.LIVES);
        add(title).row();
        add(new Label(levelName + ": defeated in wave " + waveNumber + " of " + waveCount, skin))
                .padTop(6).padBottom(24).row();

        Table buttons = new Table();
        buttons.add(button("Retry  [Enter]", onRetry)).height(50).padRight(12);
        buttons.add(button("Level select  [Esc]", onLevels)).height(50);
        add(buttons);
        open();
    }

    private TextButton button(String text, Runnable action) {
        TextButton button = new TextButton(text, skin);
        button.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                action.run();
            }
        });
        button.pad(0, 16, 0, 16);
        return button;
    }

    private void open() {
        pack();
        setPosition((TowerDefenseGame.WORLD_WIDTH - getWidth()) / 2, (TowerDefenseGame.WORLD_HEIGHT - getHeight()) / 2);
        setVisible(true);
        toFront();
    }
}
