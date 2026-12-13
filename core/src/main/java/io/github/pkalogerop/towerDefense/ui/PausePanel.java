package io.github.pkalogerop.towerDefense.ui;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import io.github.pkalogerop.towerDefense.TowerDefenseGame;

/** "Paused" panel: Resume, Restart, Settings, Level select. The screen freezes the world while it is open. */
public class PausePanel extends Table {

    public PausePanel(UiSkin skin, Runnable onResume, Runnable onRestart, Runnable onSettings, Runnable onLevels) {
        super(skin);
        setBackground("panel");
        UiSkin.blockClicksThrough(this);
        pad(24, 40, 28, 40);
        setVisible(false);

        add(new Label("Paused", skin, "heading")).padBottom(20).row();
        addButton(skin, "Resume  [Esc]", onResume);
        addButton(skin, "Restart", onRestart);
        addButton(skin, "Settings", onSettings);
        addButton(skin, "Level select", onLevels);
        pack();
        setPosition((TowerDefenseGame.WORLD_WIDTH - getWidth()) / 2, (TowerDefenseGame.WORLD_HEIGHT - getHeight()) / 2);
    }

    private void addButton(UiSkin skin, String text, Runnable action) {
        TextButton button = new TextButton(text, skin);
        button.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                action.run();
            }
        });
        add(button).width(260).height(50).padTop(10).row();
    }
}
