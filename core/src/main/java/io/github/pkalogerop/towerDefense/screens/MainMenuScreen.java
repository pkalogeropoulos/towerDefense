package io.github.pkalogerop.towerDefense.screens;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.InputAdapter;
import com.badlogic.gdx.InputProcessor;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.Container;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Stack;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import io.github.pkalogerop.towerDefense.TowerDefenseGame;
import io.github.pkalogerop.towerDefense.ui.SettingsPanel;
import io.github.pkalogerop.towerDefense.ui.UiSkin;

/**
 * The first screen: the title over a living meadow (see {@link MenuBackdrop}), plus Play / Settings / Quit
 * (also Enter / Esc).
 */
public class MainMenuScreen extends BaseScreen {

    /** How much the backdrop is dimmed behind the title and buttons. */
    private static final float VEIL = 0.35f;

    private final SettingsPanel settingsPanel;
    private final MenuBackdrop backdrop;
    /** The title and buttons: hidden while the settings are open, so the dialog stands alone. */
    private final Table root;

    public MainMenuScreen(TowerDefenseGame game) {
        super(game);
        backdrop = new MenuBackdrop(game, VEIL);

        TextButton play = button("Play  [Enter]", this::play);
        TextButton settings = button("Settings", this::openSettings);
        TextButton quit = button("Quit  [Esc]", () -> Gdx.app.exit());

        // A Table lays out its children in rows and cells, a bit like CSS grid/flexbox.
        // setFillParent(true) = the table covers the whole stage; its content is centred by default.
        root = new Table();
        root.setFillParent(true);
        root.add(title("TOWER DEFENSE")).row(); // row() = next line
        Label subtitle = new Label("ALIEN INVASION", game.skin, "heading");
        subtitle.setColor(UiSkin.GOLD);
        root.add(subtitle).padTop(4).padBottom(46).row();
        root.add(play).width(260).height(52).padBottom(14).row();
        root.add(settings).width(260).height(52).padBottom(14).row();
        root.add(quit).width(260).height(52);
        stage.addActor(root);

        settingsPanel = new SettingsPanel(game, this::closeSettings);
        stage.addActor(settingsPanel);
    }

    /** The title with a navy drop shadow (the same text, offset, behind it), so it reads over the meadow. */
    private Stack title(String text) {
        Label shadow = new Label(text, game.skin, "title-shadow");
        Container<Label> offset = new Container<>(shadow);
        offset.padLeft(5).padTop(6); // down-right, like the sprites' shadows
        Container<Label> front = new Container<>(new Label(text, game.skin, "title"));
        front.padRight(5).padBottom(6);
        return new Stack(offset, front);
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
        root.setVisible(false);
        settingsPanel.open();
    }

    private void closeSettings() {
        settingsPanel.close();
        root.setVisible(true);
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
        backdrop.update(delta); // the buttons react to events by themselves
    }

    @Override
    protected void draw() {
        backdrop.draw(game.batch, game.shapes); // the UI comes on top, drawn by BaseScreen
    }

    @Override
    public void dispose() {
        super.dispose();
        backdrop.dispose();
    }
}
