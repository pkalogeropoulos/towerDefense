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

/** The first screen: title plus Play / Quit buttons (also ENTER / ESC). */
public class MainMenuScreen extends BaseScreen {

    public MainMenuScreen(TowerDefenseGame game) {
        super(game);

        TextButton play = new TextButton("Play  [Enter]", game.skin);
        TextButton quit = new TextButton("Quit  [Esc]", game.skin);
        // ChangeListener fires when a button is clicked (or toggled): Scene2D's version of an onClick handler.
        play.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                startGame();
            }
        });
        quit.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                Gdx.app.exit();
            }
        });

        // A Table lays out its children in rows and cells, a bit like CSS grid/flexbox.
        // setFillParent(true) = the table covers the whole stage; its content is centred by default.
        Table root = new Table();
        root.setFillParent(true);
        root.add(new Label("TOWER DEFENSE", game.skin, "title")).padBottom(50).row(); // row() = next line
        root.add(play).width(260).height(52).padBottom(14).row();
        root.add(quit).width(260).height(52);
        stage.addActor(root);
    }

    private void startGame() {
        game.changeScreen(new GameScreen(game, TowerDefenseGame.FIRST_LEVEL));
    }

    /** Keyboard shortcuts. Only reached for keys the UI didn't consume (see BaseScreen.show()). */
    @Override
    protected InputProcessor screenInput() {
        return new InputAdapter() {
            @Override
            public boolean keyDown(int keycode) {
                if (keycode == Input.Keys.ENTER) {
                    startGame();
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
