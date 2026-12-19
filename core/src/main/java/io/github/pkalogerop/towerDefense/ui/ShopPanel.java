package io.github.pkalogerop.towerDefense.ui;

import static io.github.pkalogerop.towerDefense.TowerDefenseGame.MAP_ROWS;
import static io.github.pkalogerop.towerDefense.TowerDefenseGame.TILE_SIZE;
import static io.github.pkalogerop.towerDefense.TowerDefenseGame.WORLD_WIDTH;

import com.badlogic.gdx.math.Interpolation;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.Group;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.badlogic.gdx.scenes.scene2d.actions.Actions;
import com.badlogic.gdx.scenes.scene2d.ui.Button;
import com.badlogic.gdx.scenes.scene2d.ui.Image;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton.TextButtonStyle;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.utils.Align;
import io.github.pkalogerop.towerDefense.art.Sprites;
import io.github.pkalogerop.towerDefense.world.GameWorld;
import io.github.pkalogerop.towerDefense.world.TowerType;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * The tower shop, docked on the right side of the map. It slides open and closed (tab or Tab key), and gets
 * out of the way while the player is placing a tower. A click on the map (when not placing) closes it. Hovering a card shows what the tower does in a fixed
 * info box at the bottom of the panel.
 *
 * <p>Why not a floating tooltip? libGDX tooltips always animate (they grow from 5% size when shown and
 * shrink away when hidden, even with animations off), and ours were large and placed at the mouse, partly over
 * the map: sliding across the cards made big panels pop in and out, which looked like flickering. The info
 * box never moves and changes instantly.
 *
 * <p>Two states are kept apart:
 * <ul>
 *   <li><b>wanted open</b>: what the player chose with the tab (saved in the settings);</li>
 *   <li><b>shown open</b>: wanted open AND not placing a tower. Picking a card slides the panel away so the
 *       whole map is free; once placing ends (Esc, right click, selecting a tower) it slides back.</li>
 * </ul>
 * It is a {@link Group}, not a Table, because the tab sticks out to the LEFT of the panel body, outside any
 * table cell: a Group simply places its children where we say.
 */
public class ShopPanel extends Group {

    public static final float WIDTH = 220f;
    private static final float HEIGHT = MAP_ROWS * TILE_SIZE;
    private static final float TAB_WIDTH = 40f;
    private static final float TAB_HEIGHT = 84f;
    /** Tower pictures are taller than wide: towers are tall in the 3/4 view. */
    private static final float ICON_WIDTH = 56f;
    private static final float ICON_HEIGHT = 74f;
    private static final float SLIDE_SECONDS = 0.25f;
    private static final float CARD_HEIGHT = 118f;
    private static final String INFO_HINT = "Hover a tower to see what it does.";

    private final UiSkin skin;
    /** The arrow on the tab: which way the panel will slide. */
    private final Image tabArrow;
    private final Map<TowerType, Card> cards = new LinkedHashMap<>();
    private final TextButton tab;
    private final Label info;
    /** The card whose info is shown, or null for the hint. */
    private TowerType infoType;
    private final Consumer<Boolean> onOpenChanged;

    private boolean wantedOpen;
    private boolean shownOpen;

    /** One shop card: the button plus the parts whose look depends on whether the player can afford it. */
    private record Card(Button button, TowerIcon icon, Label price) {
    }

    /**
     * @param sprites       the game's sprites, for the tower pictures
     * @param onPick        a card was clicked: toggle build mode for that tower
     * @param open          initial state (from the settings)
     * @param onOpenChanged the player opened/closed the panel: save it
     */
    public ShopPanel(UiSkin skin, List<TowerType> towers, Sprites sprites,
                     Consumer<TowerType> onPick, boolean open, Consumer<Boolean> onOpenChanged) {
        this.onOpenChanged = onOpenChanged;
        setSize(WIDTH, HEIGHT);

        Table body = new Table(skin);
        body.setBackground("panel");
        body.setSize(WIDTH, HEIGHT);
        UiSkin.blockClicksThrough(body);
        body.top().pad(12, 10, 12, 10);
        body.add(new Label("Towers", skin, "heading")).colspan(2).padBottom(10).row();

        TextButtonStyle cardStyle = skin.get("toggle-small", TextButtonStyle.class); // its drawables suit a Button too
        int key = 1;
        for (TowerType type : towers) {
            TowerIcon icon = new TowerIcon(sprites.towerBody(type.baseSprite(), 1), sprites.get(type.headSprite()), ICON_WIDTH, ICON_HEIGHT);
            Label name = new Label(type.name(), skin, "small");
            name.setColor(UiSkin.TEXT);
            Label price = new Label(type.buildCost() + "g  [" + key++ + "]", skin, "small");
            price.setColor(UiSkin.GOLD);

            Button button = new Button(cardStyle);
            button.pad(4, 2, 6, 2);
            button.add(icon).row();
            button.add(name).row();
            button.add(price);
            button.setProgrammaticChangeEvents(false); // setChecked() from update() must not fire the listener
            button.addListener(new ChangeListener() {
                @Override
                public void changed(ChangeEvent event, Actor actor) {
                    onPick.accept(type);
                }
            });
            button.addListener(new InputListener() {
                // Entering the card shows its info. Moving between the card's own parts (icon, labels) also
                // fires enter: ignore those. Leaving the card does nothing: the info stays until another card
                // is entered or the mouse leaves the panel, so crossing the gap between cards doesn't flash.
                @Override
                public void enter(InputEvent event, float x, float y, int pointer, Actor fromActor) {
                    if (pointer == -1 && (fromActor == null || !fromActor.isDescendantOf(button))) showInfo(type);
                }
            });
            cards.put(type, new Card(button, icon, price));
            body.add(button).width((WIDTH - 28) / 2).height(CARD_HEIGHT).pad(2);
            if (cards.size() % 2 == 0) body.row();
        }
        if (cards.size() % 2 == 1) body.row(); // odd number of towers: close the last row
        body.addListener(new InputListener() {
            @Override
            public void exit(InputEvent event, float x, float y, int pointer, Actor toActor) {
                if (pointer == -1 && (toActor == null || !toActor.isDescendantOf(body))) showInfo(null); // left the panel
            }
        });

        // Info box: fills the rest of the panel; a fixed cell, so changing the text never moves anything.
        info = new Label(INFO_HINT, skin, "small");
        info.setWrap(true);
        info.setAlignment(Align.topLeft);
        body.add(info).colspan(2).width(WIDTH - 24).expandY().fillY().padTop(10);
        addActor(body);

        // The tab: always visible, even when the body has slid off-screen to the right.
        tab = new TextButton("Tab", skin, "small");
        tab.setBounds(-TAB_WIDTH, HEIGHT - TAB_HEIGHT - 12, TAB_WIDTH, TAB_HEIGHT);
        // An arrow icon above the "Tab" text (the font has no arrow glyphs).
        this.skin = skin;
        tabArrow = new Image(skin.getDrawable("icon-arrow-right"));
        tab.clearChildren();
        tab.add(tabArrow).size(16).row();
        tab.add(tab.getLabel());
        tab.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                toggle();
            }
        });
        addActor(tab);

        wantedOpen = shownOpen = open;
        setX(targetX());
        updateTabText();
    }

    /** Opens or closes the panel (tab click or the Tab key) and saves the choice. */
    public void toggle() {
        wantedOpen = !wantedOpen;
        onOpenChanged.accept(wantedOpen);
        updateTabText();
    }

    /** Shows {@code type}'s description and stats in the info box, or the hint when null. */
    private void showInfo(TowerType type) {
        infoType = type;
        info.setText(type == null ? INFO_HINT : TowerText.shopInfo(type));
        info.setColor(type == null ? UiSkin.TEXT_DIM : UiSkin.TEXT);
    }

    /** Makes sure the player's choice is "open" (Tab while placing a tower). */
    public void open() {
        if (!wantedOpen) toggle();
    }

    /** Makes sure the player's choice is "closed" (a click on the map while the shop is open). */
    public void close() {
        if (wantedOpen) toggle();
    }

    /** Called every frame: card states, and sliding when the shown state must change. */
    public void update(GameWorld world, TowerType buildType, boolean gameOver) {
        for (Map.Entry<TowerType, Card> entry : cards.entrySet()) {
            TowerType type = entry.getKey();
            Card card = entry.getValue();
            boolean affordable = !gameOver && world.canAfford(type.buildCost());
            if (card.button().isDisabled() == affordable) { // changed since last frame
                card.button().setDisabled(!affordable);
                card.icon().setColor(1f, 1f, 1f, affordable ? 1f : 0.35f);
                card.price().setColor(affordable ? UiSkin.GOLD : UiSkin.TEXT_DIM);
            }
            card.button().setChecked(type == buildType);
        }

        boolean shouldShow = wantedOpen && buildType == null;
        if (shouldShow != shownOpen) {
            shownOpen = shouldShow;
            clearActions(); // a new slide replaces one still running
            addAction(Actions.moveTo(targetX(), 0, SLIDE_SECONDS, Interpolation.pow3Out));
            updateTabText();
        }
    }

    /** X of the left edge of the map area this panel covers right now (the screen width when closed). */
    public float coveredFromX() {
        return getX();
    }

    private float targetX() {
        return shownOpen ? WORLD_WIDTH - WIDTH : WORLD_WIDTH;
    }

    /** An arrow to the right pushes the panel away, to the left pulls it in; "Tab" reminds of the shortcut. */
    private void updateTabText() {
        tabArrow.setDrawable(skin.getDrawable(shownOpen ? "icon-arrow-right" : "icon-arrow-left"));
    }
}
