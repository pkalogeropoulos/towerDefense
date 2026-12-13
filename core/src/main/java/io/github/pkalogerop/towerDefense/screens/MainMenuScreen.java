package io.github.pkalogerop.towerDefense.screens;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.InputAdapter;
import com.badlogic.gdx.InputProcessor;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import io.github.pkalogerop.towerDefense.TowerDefenseGame;
import io.github.pkalogerop.towerDefense.ui.SettingsPanel;

/** The first screen: title plus Play / Settings / Quit (also Enter / Esc). */
public class MainMenuScreen extends BaseScreen {

    private final SettingsPanel settingsPanel;

    public MainMenuScreen(TowerDefenseGame game) {
        super(game);

        TextButton play = button("Play  [Enter]", this::play);
        TextButton settings = button("Settings", this::openSettings);
        TextButton quit = button("Quit  [Esc]", () -> Gdx.app.exit());

        // A Table lays out its children in rows and cells, a bit like CSS grid/flexbox.
        // setFillParent(true) = the table covers the whole stage; its content is centred by default.
        Table root = new Table();
        root.setFillParent(true);
        root.add(new Label("TOWER DEFENSE", game.skin, "title")).padBottom(50).row(); // row() = next line
        root.add(play).width(260).height(52).padBottom(14).row();
        root.add(settings).width(260).height(52).padBottom(14).row();
        root.add(quit).width(260).height(52);
        stage.addActor(root);

        settingsPanel = new SettingsPanel(game, this::closeSettings);
        stage.addActor(settingsPanel);
    }

    private TextButton button(String text, Runnable action) {
        TextButton button = new TextButton(text, game.skin);
        // ChangeListener fires when a button is clicked: Scene2D's version of an onClick handler.
        button.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                action.run();
            }
        });
        return button;
    }

    private void play() {
        game.changeScreen(new LevelSelectScreen(game));
    }

    private void openSettings() {
        settingsPanel.open();
    }

    private void closeSettings() {
        settingsPanel.close();
    }

    /** Keyboard shortcuts. Only reached for keys the UI didn't consume (see BaseScreen.show()). */
    @Override
    protected InputProcessor screenInput() {
        return new InputAdapter() {
            @Override
            public boolean keyDown(int keycode) {
                if (settingsPanel.isOpen()) {
                    if (keycode == Input.Keys.ESCAPE) closeSettings();
                    return true; // while settings are open, Enter must not start a game behind them
                }
                if (keycode == Input.Keys.ENTER) {
                    play();
                    return true;
                }
                if (keycode == Input.Keys.ESCAPE) {
                    Gdx.app.exit();
                    return true;
                }
                return false;
            }
        };
    }

    @Override
    protected void update(float delta) {
        // Nothing to update: the buttons react to events.
    }

    @Override
    protected void draw() {
        // Nothing but the UI, which BaseScreen draws.
    }
}
