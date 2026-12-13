package io.github.pkalogerop.towerDefense.screens;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.utils.Align;
import io.github.pkalogerop.towerDefense.TowerDefenseGame;

/** The first screen: shows the title and waits for the player to start. */
public class MainMenuScreen extends BaseScreen {

    public MainMenuScreen(TowerDefenseGame game) {
        super(game);
    }

    @Override
    protected void update(float delta) {
        // "JustPressed" = true for one frame only, so one press = one action.
        if (Gdx.input.isKeyJustPressed(Input.Keys.ENTER) || Gdx.input.isButtonJustPressed(Input.Buttons.LEFT)) {
            game.changeScreen(new GameScreen(game));
            return; // this screen is finished; run no more of its logic
        }
        if (Gdx.input.isKeyJustPressed(Input.Keys.ESCAPE)) {
            Gdx.app.exit();
        }
    }

    @Override
    protected void draw() {
        float w = TowerDefenseGame.WORLD_WIDTH;
        game.batch.begin();
        game.font.getData().setScale(3f);
        game.font.draw(game.batch, "TOWER DEFENSE", 0, 450, w, Align.center, false);
        game.font.getData().setScale(1f); // the font is shared: always reset
        game.font.draw(game.batch, "Click or press ENTER to start   -   ESC to quit", 0, 330, w, Align.center, false);
        game.batch.end();
    }
}
