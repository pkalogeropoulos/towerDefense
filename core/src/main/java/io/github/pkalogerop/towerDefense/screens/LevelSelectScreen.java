package io.github.pkalogerop.towerDefense.screens;

import com.badlogic.gdx.Input;
import com.badlogic.gdx.InputAdapter;
import com.badlogic.gdx.InputProcessor;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.scenes.scene2d.ui.Image;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import io.github.pkalogerop.towerDefense.TowerDefenseGame;
import io.github.pkalogerop.towerDefense.data.ContentLoader;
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
    /** Card size, and the map picture on it (the images have twice these pixels: sharp on big screens). */
    private static final float CARD_WIDTH = 300, CARD_HEIGHT = 252, PREVIEW_WIDTH = 244, PREVIEW_HEIGHT = 122;
    /** The living meadow behind the cards, dimmed more than on the title screen: the cards matter here. */
    private static final float VEIL = 0.6f;

    private final MenuBackdrop backdrop;

    private final List<LevelInfo> levels;
    private final Pages pages;
    private final Table cards = new Table();
    private final Label pageTitle;
    private final TextButton previous;
    private final TextButton next;
    private int page;

    public LevelSelectScreen(TowerDefenseGame game) {
        super(game);
        backdrop = new MenuBackdrop(game, VEIL);
        levels = game.content.levels();
        pages = new Pages(levels.size(), CARDS_PER_PAGE);

        pageTitle = new Label("", game.skin, "small");
        previous = arrow("icon-arrow-left", -1);
        next = arrow("icon-arrow-right", +1);

        TextButton back = new TextButton("Back  [Esc]", game.skin);
        back.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                goBack();
            }
        });

        Table middle = new Table();
        middle.add(previous).width(56).height(120).padRight(8);
        middle.add(cards).width(CARDS_PER_ROW * (CARD_WIDTH + 20)).height(2 * (CARD_HEIGHT + 16)); // fixed: a short last page doesn't shift the arrows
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

    /** A page button showing an arrow icon (the font has no arrow glyphs). */
    private TextButton arrow(String icon, int step) {
        TextButton button = new TextButton("", game.skin);
        button.clearChildren();
        button.add(new Image(game.skin.getDrawable(icon))).size(22);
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
            cards.add(card(i, levels.get(i))).width(CARD_WIDTH).height(CARD_HEIGHT).pad(8, 10, 8, 10);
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
        card.pad(12);

        Image preview = preview(level);
        if (preview != null) {
            if (!unlocked) preview.setColor(0.35f, 0.38f, 0.45f, 1f); // locked: a dark, cold picture
            card.add(preview).size(PREVIEW_WIDTH, PREVIEW_HEIGHT).row();
        }
        Label number = new Label("Level " + (index + 1), game.skin, "small");
        Label name = new Label(level.name(), game.skin, "heading");
        if (!unlocked) name.setColor(UiSkin.TEXT_DIM);
        card.add(number).padTop(6).row();
        card.add(name).padTop(2).expandY().row();

        TextButton play = new TextButton(unlocked ? "Play" : "Locked", game.skin);
        play.setDisabled(!unlocked); // disabled buttons ignore clicks: no extra check needed in the listener
        play.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                game.changeScreen(new GameScreen(game, index));
            }
        });
        Table bottom = new Table();
        bottom.add(game.skin.stars(game.progress.stars(level.id()), 3, 24)).padRight(14);
        bottom.add(play).width(120).height(40);
        card.add(bottom);
        return card;
    }

    /** The map's picture (previews/&lt;map&gt; in the atlas, made by gradlew mapPreviews), or null if there is none. */
    private Image preview(LevelInfo level) {
        String map = ContentLoader.loadLevel(level.file(), game.content).mapFile();     // e.g. maps/level7.tmx
        String name = map.substring(map.lastIndexOf('/') + 1).replace(".tmx", "");
        TextureRegion region = game.atlas.findRegion("previews/" + name);
        return region == null ? null : new Image(region);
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
        backdrop.update(delta);
    }

    @Override
    protected void draw() {
        backdrop.draw(game.batch, game.shapes);
    }

    @Override
    public void dispose() {
        super.dispose();
        backdrop.dispose();
    }
}
