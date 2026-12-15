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
import io.github.pkalogerop.towerDefense.ui.Pages;
import io.github.pkalogerop.towerDefense.ui.UiSkin;
import java.util.List;

/**
 * The levels from data/levels.json as cards, {@value #CARDS_PER_ROW} per row, on pages ("worlds") of
 * {@value #CARDS_PER_PAGE}: number, name, best stars, and Play, or "Locked". The arrows (or the Left/Right keys)
 * change page; the screen opens on the page of the next level to play.
 */
public class LevelSelectScreen extends BaseScreen {

    private static final int CARDS_PER_ROW = 3;
    private static final int CARDS_PER_PAGE = 6;

    private final List<LevelInfo> levels;
    private final Pages pages;
    private final Table cards = new Table();
    private final Label pageTitle;
    private final TextButton previous;
    private final TextButton next;
    private int page;

    public LevelSelectScreen(TowerDefenseGame game) {
        super(game);
        levels = game.content.levels();
        pages = new Pages(levels.size(), CARDS_PER_PAGE);

        pageTitle = new Label("", game.skin, "small");
        previous = arrow("<", -1);
        next = arrow(">", +1);

        TextButton back = new TextButton("Back  [Esc]", game.skin);
        back.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                goBack();
            }
        });

        Table middle = new Table();
        middle.add(previous).width(56).height(120).padRight(8);
        middle.add(cards).width(CARDS_PER_ROW * 320).height(2 * 230); // fixed: a short last page doesn't shift the arrows
        middle.add(next).width(56).height(120).padLeft(8);

        Table root = new Table();
        root.setFillParent(true);
        root.add(new Label("Choose a level", game.skin, "heading")).row();
        root.add(pageTitle).padTop(4).padBottom(6).row();
        root.add(middle).row();
        root.add(back).width(220).height(50).padTop(14);
        stage.addActor(root);

        showPage(pages.pageOf(nextToPlay()));
    }

    /** The first unlocked level that was never won; if all unlocked ones are won, the last unlocked one. */
    private int nextToPlay() {
        int lastUnlocked = 0;
        for (int i = 0; i < levels.size(); i++) {
            if (!game.progress.isUnlocked(i)) continue;
            if (game.progress.stars(levels.get(i).id()) == 0) return i;
            lastUnlocked = i;
        }
        return lastUnlocked;
    }

    private TextButton arrow(String text, int step) {
        TextButton button = new TextButton(text, game.skin);
        button.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                showPage(page + step);
            }
        });
        return button;
    }

    /** Rebuilds the cards for {@code newPage} (clamped to the existing pages). */
    private void showPage(int newPage) {
        page = pages.clamp(newPage);
        cards.clearChildren();
        cards.top().left();
        for (int i = pages.first(page); i < pages.end(page); i++) {
            cards.add(card(i, levels.get(i))).width(300).height(210).pad(10);
            if ((i - pages.first(page) + 1) % CARDS_PER_ROW == 0) cards.row(); // start a new row of cards
        }
        pageTitle.setText("World " + (page + 1) + " of " + pages.count() + "   (Left / Right to change)");
        previous.setDisabled(page == 0);
        next.setDisabled(page == pages.count() - 1);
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
                switch (keycode) {
                    case Input.Keys.ESCAPE -> goBack();
                    case Input.Keys.LEFT -> showPage(page - 1);
                    case Input.Keys.RIGHT -> showPage(page + 1);
                    default -> {
                        return false;
                    }
                }
                return true;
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
