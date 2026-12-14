package io.github.pkalogerop.towerDefense.screens;

import com.badlogic.gdx.Input;
import com.badlogic.gdx.InputAdapter;
import com.badlogic.gdx.InputProcessor;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import io.github.pkalogerop.towerDefense.TowerDefenseGame;
import io.github.pkalogerop.towerDefense.data.LevelInfo;
import io.github.pkalogerop.towerDefense.ui.UiSkin;
import java.util.List;

/** One card per level (from data/levels.json), {@value #CARDS_PER_ROW} per row: number, name, best stars, and Play, or "Locked". */
public class LevelSelectScreen extends BaseScreen {

    private static final int CARDS_PER_ROW = 3;

    public LevelSelectScreen(TowerDefenseGame game) {
        super(game);

        Table cards = new Table();
        List<LevelInfo> levels = game.content.levels();
        for (int i = 0; i < levels.size(); i++) {
            cards.add(card(i, levels.get(i))).width(300).height(210).pad(10);
            if ((i + 1) % CARDS_PER_ROW == 0) cards.row(); // start a new row of cards
        }

        TextButton back = new TextButton("Back  [Esc]", game.skin);
        back.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                goBack();
            }
        });

        Table root = new Table();
        root.setFillParent(true);
        root.add(new Label("Choose a level", game.skin, "heading")).padBottom(16).row();
        root.add(cards).row();
        root.add(back).width(220).height(50).padTop(18);
        stage.addActor(root);
    }

    private Table card(int index, LevelInfo level) {
        boolean unlocked = game.progress.isUnlocked(index);
        Table card = new Table(game.skin);
        card.setBackground("panel");
        card.pad(18);

        Label number = new Label("Level " + (index + 1), game.skin, "small");
        Label name = new Label(level.name(), game.skin, "heading");
        if (!unlocked) name.setColor(UiSkin.TEXT_DIM);
        card.add(number).row();
        card.add(name).padTop(4).row();
        card.add(game.skin.stars(game.progress.stars(level.id()), 3, 32)).padTop(12).expandY().row();

        TextButton play = new TextButton(unlocked ? "Play" : "Locked", game.skin);
        play.setDisabled(!unlocked); // disabled buttons ignore clicks: no extra check needed in the listener
        play.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                game.changeScreen(new GameScreen(game, index));
            }
        });
        card.add(play).width(180).height(48);
        return card;
    }

    private void goBack() {
        game.changeScreen(new MainMenuScreen(game));
    }

    @Override
    protected InputProcessor screenInput() {
        return new InputAdapter() {
            @Override
            public boolean keyDown(int keycode) {
                if (keycode == Input.Keys.ESCAPE) {
                    goBack();
                    return true;
                }
                return false;
            }
        };
    }

    @Override
    protected void update(float delta) {
    }

    @Override
    protected void draw() {
    }
}
