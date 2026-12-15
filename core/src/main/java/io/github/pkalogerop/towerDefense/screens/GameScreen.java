package io.github.pkalogerop.towerDefense.screens;

import static io.github.pkalogerop.towerDefense.TowerDefenseGame.MAP_COLS;
import static io.github.pkalogerop.towerDefense.TowerDefenseGame.MAP_ROWS;
import static io.github.pkalogerop.towerDefense.TowerDefenseGame.TILE_SIZE;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.InputAdapter;
import com.badlogic.gdx.InputProcessor;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.g2d.TextureAtlas;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer.ShapeType;
import com.badlogic.gdx.maps.tiled.renderers.OrthogonalTiledMapRenderer;
import com.badlogic.gdx.math.Interpolation;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.GdxRuntimeException;
import com.badlogic.gdx.scenes.scene2d.actions.Actions;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.utils.Align;
import io.github.pkalogerop.towerDefense.TowerDefenseGame;
import io.github.pkalogerop.towerDefense.audio.SoundBank.Sfx;
import io.github.pkalogerop.towerDefense.effects.Effects;
import io.github.pkalogerop.towerDefense.effects.Lightning;
import io.github.pkalogerop.towerDefense.data.ContentLoader;
import io.github.pkalogerop.towerDefense.data.GameContent;
import io.github.pkalogerop.towerDefense.data.LevelData;
import io.github.pkalogerop.towerDefense.data.LevelInfo;
import io.github.pkalogerop.towerDefense.ui.GameOverPanel;
import io.github.pkalogerop.towerDefense.ui.Hud;
import io.github.pkalogerop.towerDefense.ui.PausePanel;
import io.github.pkalogerop.towerDefense.ui.SettingsPanel;
import io.github.pkalogerop.towerDefense.ui.ShopPanel;
import io.github.pkalogerop.towerDefense.ui.TowerPanel;
import io.github.pkalogerop.towerDefense.ui.UiSkin;
import io.github.pkalogerop.towerDefense.world.Enemy;
import io.github.pkalogerop.towerDefense.world.EnemyType;
import io.github.pkalogerop.towerDefense.world.GameEvents;
import io.github.pkalogerop.towerDefense.world.GameWorld;
import io.github.pkalogerop.towerDefense.world.Level;
import io.github.pkalogerop.towerDefense.world.Projectile;
import io.github.pkalogerop.towerDefense.world.RoadMarks;
import io.github.pkalogerop.towerDefense.world.Tower;
import io.github.pkalogerop.towerDefense.world.TowerType;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The gameplay screen ("view"). Passes input to the {@link GameWorld} ("model"), advances it every frame,
 * and draws the map, towers, enemies and projectiles. The UI (top bar, tower panel, game-over panel) is
 * Scene2D, drawn by BaseScreen's stage on top.
 *
 * <p>UI state lives here, not in the world, because it is about the interface rather than the rules:
 * <ul>
 *   <li><b>build mode</b> ({@link #buildType} != null): clicks on free tiles build that tower</li>
 *   <li><b>selection</b> ({@link #selectedTower} != null): the tower panel is open; U upgrades, S sells</li>
 * </ul>
 * The two are mutually exclusive. Right click (or Esc) clears both.
 *
 * <p>Input path: click → Stage (buttons/panels) → if not handled → {@link #screenInput()} (map + keys).
 *
 * <p>All numbers (towers, enemies, waves, gold, lives) come from the JSON files in assets/data.
 * F5 reloads them and restarts the level: edit, F5, play.
 */
public class GameScreen extends BaseScreen {

    private static final float HP_BAR_WIDTH = 32f;
    private static final float HP_BAR_HEIGHT = 4f;
    private static final Color SELECTION_COLOR = new Color(0.4f, 0.8f, 1f, 1f);

    /**
     * Kenney's turret heads point UP (90 degrees) while libGDX's angle 0 points RIGHT, so we subtract 90.
     * Each head rotates around its body centre, which differs per image (the barrel takes part of the top):
     * that pivot, and the barrel length for the muzzle flash, come from towers.json ("headPivotY",
     * "barrelLength"). Rotating around the wrong point would make the head wobble.
     */
    private static final float HEAD_ANGLE_OFFSET = -90f;
    /** Kenney projectiles (rockets) point UP; libGDX's angle 0 points right. */
    private static final float SPRITE_UP_OFFSET = -90f;
    /** Where an aircraft's shadow falls (sun from the top left). */
    private static final float SHADOW_OFFSET_X = 10f;
    private static final float SHADOW_OFFSET_Y = -14f;
    private static final Color SLOWED_TINT = new Color(0.6f, 0.8f, 1f, 1f);

    /** All sprites, packed by the Gradle task packTextures from assets-raw/sprites. */
    private static final String ATLAS_FILE = "atlas/sprites.atlas";
    // Effect sprites (view only, not in the data files): atlas region names.
    private static final String FX_FLASH = "fx_flash";
    private static final String FX_SPARK = "fx_spark";
    private static final String FX_SCORCH = "fx_scorch";
    private static final String FX_EXPLOSION = "fx_explosion";
    private static final String FX_FROST = "fx_frost";
    private static final String FX_RING = "fx_ring";
    private static final String FX_DUST = "fx_dust";
    /** The Snare Tower's net: its projectile sprite, also drawn over snared enemies. */
    private static final String NET_SPRITE = "net";
    /** A thrown net starts folded (small) and is fully open after this many world units of flight. */
    private static final float NET_START_SCALE = 0.4f;
    private static final float NET_OPEN_DISTANCE = 100f;
    private static final float NET_SPIN_DEG_PER_SEC = 540f;
    /** The net over a snared enemy fades out during its last this-many seconds. */
    private static final float NET_FADE_SECONDS = 0.4f;
    /** The explosion image's fire disc has a 30 px radius: scale = splash radius / 30 makes it cover the blast. */
    private static final float EXPLOSION_IMAGE_RADIUS = 30f;
    /** Seconds between two trail puffs (Moto dust). */
    private static final float TRAIL_INTERVAL = 0.06f;
    /** Road marks: chevron arm length, line width, distance between the two chevrons (world units). */
    private static final float MARK_SIZE = 9f;
    private static final float MARK_WIDTH = 3f;
    private static final float MARK_GAP = 13f;
    /** Road marks: average opacity, how much it pulses, and how fast (radians per second). Subtle on purpose. */
    private static final float MARK_ALPHA = 0.3f;
    private static final float MARK_PULSE = 0.07f;
    private static final float MARK_PULSE_SPEED = 1.6f;
    /** The flash flame's rounded base is 14 px above the bottom of its image: that point sits on the barrel end. */
    private static final float FLASH_BASE_Y = 14f;
    private static final float FIRE_SOUND_VOLUME = 0.35f;

    private static final float MESSAGE_SECONDS = 1.5f;
    private static final float ERROR_MESSAGE_SECONDS = 8f;

    /** Position in data/levels.json, kept for Retry, Next level and F5. */
    private final int levelIndex;
    private final LevelInfo levelInfo;
    private final int startingLives;
    private final Level level;
    private final GameWorld world;
    /** Subtle entrance/exit marks on the roads (never on flight lanes). */
    private final List<RoadMarks.Mark> roadMarks;
    /** Draws the Tiled map. Shares our SpriteBatch, so it does not own (or dispose) it. */
    private final OrthogonalTiledMapRenderer mapRenderer;

    /**
     * One texture holding every sprite, plus where each one is. This screen loaded it, so it disposes it.
     * Drawing only from this texture lets the SpriteBatch draw all sprites without switching textures.
     */
    private final TextureAtlas atlas;
    /** Sprite regions by name, looked up once (findRegion searches a list, too slow for every frame). */
    private final Map<String, TextureRegion> regions = new HashMap<>();

    // UI (Scene2D actors, added to the stage).
    private final Hud hud;
    private final ShopPanel shopPanel;
    private final TowerPanel towerPanel;
    private final GameOverPanel gameOverPanel;
    private final PausePanel pausePanel;
    private final SettingsPanel settingsPanel;
    private final Label messageLabel;
    /** F3 overlay: FPS and GL work per frame, in a dark panel at the top left of the map. */
    private final Label debugLabel;
    private final Table debugPanel;

    /** Scorch marks: drawn on the ground, under towers and enemies. */
    private final Effects groundEffects = new Effects();
    /** Flashes and sparks: drawn above everything else in the world. */
    private final Effects airEffects = new Effects();
    /** Tesla chain bolts, drawn with the ShapeRenderer above the sprites. */
    private final Lightning lightning = new Lightning();
    /** Game time in seconds, for animations such as the spinning nets. */
    private float animTime;

    /** Time since the last trail puff. */
    private float trailTimer;

    /** Game speed multiplier, 1 or 2 (key F / HUD button). */
    private int speed = 1;
    /** While true the world and effects don't advance; the UI keeps working. */
    private boolean paused;
    /** Profiler numbers of the last finished frame, shown by the F3 overlay. */
    private int lastDrawCalls;
    private int lastTextureBindings;

    /** Tower type placed by clicks, or null when not in build mode. */
    private TowerType buildType;
    /** Tower shown in the tower panel, or null. */
    private Tower selectedTower;

    // Tile under the mouse, or -1 when the mouse is outside the map or over a UI panel.
    private int hoverCol = -1;
    private int hoverRow = -1;

    /** Reused every frame, so we don't create new objects 60 times per second. */
    private final Vector2 mouse = new Vector2();
    private final Vector2 previewPos = new Vector2();

    // Debug overlays, toggled with G and P (off by default now that there is a real UI).
    private boolean showGrid = false;
    private boolean showPath = false;

    /** @param levelIndex position of the level in data/levels.json (0 = first level) */
    public GameScreen(TowerDefenseGame game, int levelIndex) {
        super(game);
        this.levelIndex = levelIndex;
        this.levelInfo = game.content.levels().get(levelIndex);
        LevelData data = ContentLoader.loadLevel(levelInfo.file(), game.content);
        this.startingLives = data.startingLives();
        level = Level.load(data.mapFile());
        world = new GameWorld(level.getPaths(), level, data.waves(),
                data.startingLives(), data.startingGold(), data.waveClearBonus());
        roadMarks = RoadMarks.compute(level.getPaths(), data.waves(), MAP_COLS * TILE_SIZE, MAP_ROWS * TILE_SIZE);
        // Unit scale 1: one map pixel = one world unit, so a 64px tile spans 64 world units like our grid.
        mapRenderer = new OrthogonalTiledMapRenderer(level.getMap(), 1f, game.batch);

        atlas = new TextureAtlas(ATLAS_FILE);
        List<String> names = new ArrayList<>();
        for (EnemyType type : game.content.enemies()) names.addAll(type.allSprites());
        for (TowerType type : game.content.towers()) names.addAll(type.sprites());
        names.addAll(List.of(FX_FLASH, FX_SPARK, FX_SCORCH, FX_EXPLOSION, FX_FROST, FX_RING, FX_DUST, NET_SPRITE));
        for (String name : names) {
            TextureRegion region = atlas.findRegion(name);
            if (region == null) {
                atlas.dispose();
                throw new GdxRuntimeException(ATLAS_FILE + " has no sprite '" + name
                        + "' (add assets-raw/sprites/" + name + ".png and run gradlew packTextures)");
            }
            regions.put(name, region);
        }

        // UI. Method references (this::upgradeSelected) are passed as the buttons' callbacks.
        hud = new Hud(game.skin, world::startNextWave, this::toggleSpeed, this::pause);
        shopPanel = new ShopPanel(game.skin, game.content.towers(), regions::get, this::toggleBuildMode,
                game.settings.shopOpen(), game.settings::setShopOpen);
        towerPanel = new TowerPanel(game.skin, this::upgradeSelected, this::sellSelected);
        gameOverPanel = new GameOverPanel(game.skin, this::nextLevel, this::playAgain, this::goToLevelSelect);
        pausePanel = new PausePanel(game.skin, this::resumeGame, this::playAgain, this::openSettings, this::goToLevelSelect);
        settingsPanel = new SettingsPanel(game, this::closeSettings);
        messageLabel = new Label("", game.skin);
        messageLabel.setColor(UiSkin.WARNING);
        messageLabel.setAlignment(Align.top);
        messageLabel.setWrap(true); // long messages (data errors) break into several lines
        messageLabel.setBounds(40, MAP_ROWS * TILE_SIZE - 100, TowerDefenseGame.WORLD_WIDTH - 80, 90);
        messageLabel.setTouchable(Touchable.disabled); // purely visual: clicks go through it

        // Actors added later are drawn on top.
        stage.addActor(shopPanel);
        stage.addActor(towerPanel); // above the shop
        stage.addActor(hud);
        stage.addActor(messageLabel);
        stage.addActor(gameOverPanel);
        stage.addActor(pausePanel);
        stage.addActor(settingsPanel);

        // A Label on its own has size 0x0 until something lays it out, so it goes inside a Table ("panel"
        // background) that we pack() whenever the text changes.
        debugLabel = new Label("", game.skin);
        debugPanel = new Table(game.skin);
        debugPanel.setBackground("panel");
        debugPanel.pad(4, 4, 4, 4);
        debugPanel.add(debugLabel);
        debugPanel.setTouchable(Touchable.disabled);
        debugPanel.setVisible(false);
        stage.addActor(debugPanel);
        if (game.profiler.isEnabled()) game.profiler.disable(); // in case the previous screen left it on

        world.setEvents(new ScreenEvents());
        if (game.settings.showFps()) toggleDebugOverlay();
    }

    // ------------------------------------------------------------------------------------------ input

    /** Map clicks and keyboard shortcuts: everything the UI didn't handle first. */
    @Override
    protected InputProcessor screenInput() {
        return new InputAdapter() {
            @Override
            public boolean touchDown(int screenX, int screenY, int pointer, int button) {
                if (isGameOver() || paused) return true; // the map is frozen behind a panel
                updateHover();
                boolean wasPlacing = buildType != null;
                if (button == Input.Buttons.RIGHT) {
                    clearModes();
                } else if (button == Input.Buttons.LEFT) {
                    handleLeftClick();
                }
                // A map click closes the shop, except while placing: then the shop is already slid away and
                // comes back by itself when placing ends (also when this very click ended it).
                // Clicks on the shop itself never get here: the stage handles them first.
                if (!wasPlacing && buildType == null) shopPanel.close();
                return true;
            }

            @Override
            public boolean keyDown(int keycode) {
                return handleKey(keycode);
            }
        };
    }

    private boolean handleKey(int keycode) {
        if (settingsPanel.isOpen()) {
            if (keycode == Input.Keys.ESCAPE) closeSettings(); // back to the pause panel
            return true;
        }
        if (isGameOver()) {
            if (keycode == Input.Keys.ENTER) {
                if (world.getState() == GameWorld.State.WON && hasNextLevel()) nextLevel();
                else playAgain();
            } else if (keycode == Input.Keys.ESCAPE) {
                goToLevelSelect();
            }
            return true;
        }
        if (paused) {
            if (keycode == Input.Keys.ESCAPE) resumeGame();
            return true; // no shortcuts while paused
        }
        switch (keycode) {
            case Input.Keys.ESCAPE -> {
                // First Esc cancels build mode / selection; Esc with nothing to cancel pauses.
                if (buildType != null || selectedTower != null) clearModes();
                else pause();
            }
            case Input.Keys.SPACE -> world.startNextWave(); // ignored mid-wave
            case Input.Keys.TAB -> {
                // While placing, the shop is hidden: Tab cancels placing and brings it back.
                if (buildType != null) {
                    buildType = null;
                    shopPanel.open();
                } else {
                    shopPanel.toggle();
                }
            }
            case Input.Keys.NUM_1, Input.Keys.NUM_2, Input.Keys.NUM_3, Input.Keys.NUM_4, Input.Keys.NUM_5,
                 Input.Keys.NUM_6, Input.Keys.NUM_7, Input.Keys.NUM_8, Input.Keys.NUM_9 -> {
                // Key 1 = first tower in towers.json, key 2 = second, ...
                List<TowerType> towers = game.content.towers();
                int index = keycode - Input.Keys.NUM_1;
                if (index < towers.size()) toggleBuildMode(towers.get(index));
            }
            case Input.Keys.F5 -> reloadData();
            case Input.Keys.U -> upgradeSelected();
            case Input.Keys.S -> sellSelected();
            case Input.Keys.G -> showGrid = !showGrid;
            case Input.Keys.P -> showPath = !showPath;
            case Input.Keys.F -> toggleSpeed();
            // F3, or ` (backtick, left of 1) for laptops where F-keys need Fn.
            case Input.Keys.F3, Input.Keys.GRAVE -> toggleDebugOverlay();
            default -> {
                return false; // not ours
            }
        }
        return true;
    }

    /** Shop button / number key: enter build mode for this type, or leave it if already active. */
    private void toggleBuildMode(TowerType type) {
        if (buildType == type) {
            buildType = null;
        } else if (!world.canAfford(type.buildCost())) {
            showMessage("Not enough gold");
        } else {
            buildType = type;
            selectedTower = null;
        }
    }

    private void clearModes() {
        buildType = null;
        selectedTower = null;
    }

    private void handleLeftClick() {
        if (hoverCol == -1) return; // outside the map

        Tower clicked = world.towerAt(hoverCol, hoverRow);
        if (clicked != null) {
            // Clicking a tower always selects it, even in build mode.
            selectedTower = clicked;
            buildType = null;
        } else if (buildType != null) {
            // The world enforces the rules; we only check first to pick a helpful message.
            if (!world.canBuild(hoverCol, hoverRow)) {
                showMessage("Can't build here");
            } else if (!world.canAfford(buildType.buildCost())) {
                showMessage("Not enough gold");
            } else {
                world.buildTower(buildType, hoverCol, hoverRow); // stay in build mode to place more
            }
        } else {
            selectedTower = null; // click on empty ground = deselect
        }
    }

    private void upgradeSelected() {
        if (selectedTower == null) return;
        if (selectedTower.isMaxLevel()) {
            showMessage("Max level");
        } else if (!world.canAfford(selectedTower.upgradeCost())) {
            showMessage("Not enough gold");
        } else {
            world.upgradeTower(selectedTower);
        }
    }

    private void sellSelected() {
        if (selectedTower == null) return;
        if (world.sellTower(selectedTower)) selectedTower = null; // it no longer exists
    }

    private void playAgain() {
        game.changeScreen(new GameScreen(game, levelIndex));
    }

    private boolean hasNextLevel() {
        return levelIndex + 1 < game.content.levels().size();
    }

    private void nextLevel() {
        if (hasNextLevel()) game.changeScreen(new GameScreen(game, levelIndex + 1));
    }

    /**
     * Freezes the game and shows the pause panel. Also called by libGDX when the window is minimised:
     * {@link com.badlogic.gdx.Screen#pause()}, so the game never runs on while the player is away.
     */
    @Override
    public void pause() {
        if (paused || isGameOver()) return;
        paused = true;
        clearModes();
        pausePanel.setVisible(true);
        pausePanel.toFront();
    }

    /**
     * Not named resume(): Screen.resume() is called by libGDX when the window comes back, and the game should
     * stay paused until the player chooses Resume.
     */
    private void resumeGame() {
        paused = false;
        pausePanel.setVisible(false);
    }

    private void openSettings() {
        pausePanel.setVisible(false);
        settingsPanel.open();
    }

    private void closeSettings() {
        settingsPanel.close();
        if (paused) pausePanel.setVisible(true);
    }

    /**
     * Developer shortcut (F5): re-reads every JSON file and restarts the level with the new numbers.
     * If anything is invalid, the error is shown on screen and the current game simply continues.
     */
    private void reloadData() {
        GameContent oldContent = game.content;
        try {
            game.content = ContentLoader.loadContent();
            game.changeScreen(new GameScreen(game, Math.min(levelIndex, game.content.levels().size() - 1))); // validates the level too
        } catch (RuntimeException e) { // DataException, or e.g. a missing map/sprite file
            game.content = oldContent;
            Gdx.app.error("Data", "Reload failed", e);
            showMessage(e.getMessage(), ERROR_MESSAGE_SECONDS);
        }
    }

    private void goToLevelSelect() {
        game.changeScreen(new LevelSelectScreen(game));
    }

    /** Shows a short warning that fades out. */
    private void showMessage(String text) {
        showMessage(text, MESSAGE_SECONDS);
    }

    /**
     * Shows a message for {@code seconds}. Scene2D "actions" animate actors over time: here wait, then fade
     * out over the last 0.5 s. They run in stage.act(), which BaseScreen calls every frame.
     */
    private void showMessage(String text, float seconds) {
        game.sounds.playPlain(Sfx.ERROR);
        messageLabel.setText(text);
        messageLabel.clearActions();
        messageLabel.getColor().a = 1f;
        messageLabel.addAction(Actions.sequence(Actions.delay(seconds - 0.5f), Actions.fadeOut(0.5f)));
    }

    private boolean isGameOver() {
        return world.getState() == GameWorld.State.WON || world.getState() == GameWorld.State.LOST;
    }

    /** Tile under the mouse, ignoring positions outside the map or over a UI panel. */
    private void updateHover() {
        // Window pixels (y=0 at TOP) -> world units (y=0 at BOTTOM), accounting for scale and letterbox bars.
        viewport.unproject(mouse.set(Gdx.input.getX(), Gdx.input.getY()));

        boolean insideMap = mouse.x >= 0 && mouse.y >= 0
                && mouse.x < MAP_COLS * TILE_SIZE && mouse.y < MAP_ROWS * TILE_SIZE;
        // The stage shares our viewport, so world coordinates are also stage coordinates.
        boolean overUi = stage.hit(mouse.x, mouse.y, true) != null;
        if (insideMap && !overUi) {
            hoverCol = (int) (mouse.x / TILE_SIZE);
            hoverRow = (int) (mouse.y / TILE_SIZE);
        } else {
            hoverCol = hoverRow = -1;
        }
    }

    /**
     * Every TRAIL_INTERVAL seconds: a fading puff behind each moving enemy that has a "trail" sprite, and skid
     * dust in front of each ground enemy being knocked back (it slides backwards, so the dust it kicks up is
     * left where it just was, ahead of where it faces).
     */
    private void spawnTrails(float delta) {
        trailTimer += delta;
        if (trailTimer < TRAIL_INTERVAL) return;
        trailTimer -= TRAIL_INTERVAL;
        for (Enemy enemy : world.getEnemies()) {
            if (enemy.isBeingPushed()) {
                if (!enemy.isFlying()) puff(enemy, FX_DUST, 16f, 0.9f);
            } else if (enemy.getType().trailSprite() != null) {
                puff(enemy, enemy.getType().trailSprite(), -14f, 0.8f);
            }
        }
    }

    /**
     * A fading puff {@code ahead} units in front of the enemy (negative = behind it). Aircraft puffs (contrails)
     * go on the air layer, so they show above towers instead of being hidden under them.
     */
    private void puff(Enemy enemy, String sprite, float ahead, float alpha) {
        float x = enemy.getPosition().x + MathUtils.cosDeg(enemy.getAngleDeg()) * ahead;
        float y = enemy.getPosition().y + MathUtils.sinDeg(enemy.getAngleDeg()) * ahead;
        (enemy.isFlying() ? airEffects : groundEffects).addCentered(regions.get(sprite), x, y, MathUtils.random(360f), 0.5f, 0.5f, 1.2f, alpha, 0f);
    }

    private void toggleSpeed() {
        speed = speed == 1 ? 2 : 1;
    }

    private void toggleDebugOverlay() {
        boolean on = !debugPanel.isVisible();
        debugPanel.setVisible(on);
        if (on) game.profiler.enable(); else game.profiler.disable();
    }

    @Override
    protected void update(float delta) {
        updateHover();
        if (!paused) {
            // 2x speed = two normal steps per frame, NOT one step of 2 * delta: each step stays as small (and
            // accurate) as at 1x, the same reason we cap delta in BaseScreen.
            for (int i = 0; i < speed; i++) world.update(delta);
            groundEffects.update(delta * speed);
            airEffects.update(delta * speed);
            lightning.update(delta * speed);
            animTime += delta * speed;
            spawnTrails(delta * speed);
        }

        // Refresh the UI from the (possibly changed) game state.
        hud.update(world, speed);
        shopPanel.update(world, buildType, isGameOver());
        towerPanel.update(isGameOver() ? null : selectedTower, world, shopPanel.coveredFromX());
        if (debugPanel.isVisible()) {
            String text = "FPS " + Gdx.graphics.getFramesPerSecond()
                    + "    draw calls " + lastDrawCalls + "    texture switches " + lastTextureBindings;
            if (!debugLabel.textEquals(text)) { // only re-layout when the numbers changed
                debugLabel.setText(text);
                debugPanel.pack();
                debugPanel.setPosition(8, MAP_ROWS * TILE_SIZE - debugPanel.getHeight() - 8);
            }
        }
    }

    /** Reads the GL profiler after the whole frame (world + UI) was drawn, then resets it for the next frame. */
    @Override
    protected void afterFrame() {
        if (!game.profiler.isEnabled()) return;
        lastDrawCalls = game.profiler.getDrawCalls();
        lastTextureBindings = game.profiler.getTextureBindings();
        game.profiler.reset();
    }

    // ---------------------------------------------------------------------------------------- drawing

    @Override
    protected void draw() {
        // Draw order = back to front: later things appear on top. The UI comes after all of this.
        mapRenderer.setView(camera);
        mapRenderer.render();

        drawRoadMarks();
        drawGridAndHover();
        if (showPath) drawPath();
        drawSelection();
        drawSprites();
        lightning.draw(game.shapes);
        drawBuildPreview();
        drawHpBars();
    }

    /**
     * Two small chevrons on each road end, pointing the way enemies walk: pale at entrances, faintly red at exits.
     * Kept subtle on purpose (low alpha, a slow "breathing" pulse) and drawn under towers and enemies.
     */
    private void drawRoadMarks() {
        if (roadMarks.isEmpty()) return;
        float alpha = MARK_ALPHA + MARK_PULSE * MathUtils.sin(animTime * MARK_PULSE_SPEED);
        Gdx.gl.glEnable(GL20.GL_BLEND);
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        game.shapes.begin(ShapeType.Filled);
        for (RoadMarks.Mark mark : roadMarks) {
            if (mark.exit()) game.shapes.setColor(1f, 0.35f, 0.3f, alpha);
            else game.shapes.setColor(1f, 1f, 1f, alpha);
            float cos = MathUtils.cosDeg(mark.angleDeg()), sin = MathUtils.sinDeg(mark.angleDeg());
            for (float along : new float[]{-MARK_GAP / 2, MARK_GAP / 2}) {
                // A ">" whose tip is "along" units ahead of the mark centre, in the walking direction.
                float tipX = mark.x() + cos * along, tipY = mark.y() + sin * along;
                float backX = tipX - cos * MARK_SIZE, backY = tipY - sin * MARK_SIZE;
                game.shapes.rectLine(backX - sin * MARK_SIZE, backY + cos * MARK_SIZE, tipX, tipY, MARK_WIDTH);
                game.shapes.rectLine(backX + sin * MARK_SIZE, backY - cos * MARK_SIZE, tipX, tipY, MARK_WIDTH);
            }
        }
        game.shapes.end();
        Gdx.gl.glDisable(GL20.GL_BLEND);
    }

    /** Grid lines and, in build mode, the red "can't build here" tile. Translucent, so blending must be on. */
    private void drawGridAndHover() {
        Gdx.gl.glEnable(GL20.GL_BLEND);

        if (buildType != null && hoverCol != -1 && !world.canBuild(hoverCol, hoverRow) && !isGameOver()) {
            game.shapes.begin(ShapeType.Filled);
            game.shapes.setColor(1f, 0.2f, 0.2f, 0.35f);
            game.shapes.rect(hoverCol * TILE_SIZE, hoverRow * TILE_SIZE, TILE_SIZE, TILE_SIZE);
            game.shapes.end();
        }

        if (showGrid) {
            game.shapes.begin(ShapeType.Line);
            game.shapes.setColor(0f, 0f, 0f, 0.2f);
            for (int col = 0; col < MAP_COLS; col++) {
                for (int row = 0; row < MAP_ROWS; row++) {
                    game.shapes.rect(col * TILE_SIZE, row * TILE_SIZE, TILE_SIZE, TILE_SIZE);
                }
            }
            game.shapes.end();
        }

        Gdx.gl.glDisable(GL20.GL_BLEND);
    }

    /** Enemy route: a thick yellow line through the waypoints, with a dot on each waypoint. */
    /** Every enemy route: a thick yellow line through the waypoints, with a dot on each waypoint. */
    private void drawPath() {
        game.shapes.begin(ShapeType.Filled);
        game.shapes.setColor(1f, 0.85f, 0.1f, 1f);
        for (List<Vector2> path : level.getPaths().values()) {
            for (int i = 0; i + 1 < path.size(); i++) {
                Vector2 a = path.get(i), b = path.get(i + 1);
                game.shapes.rectLine(a.x, a.y, b.x, b.y, 3f);
            }
            for (Vector2 p : path) game.shapes.circle(p.x, p.y, 6f);
        }
        game.shapes.end();
    }

    /** The selected tower: its current range and a highlighted tile. */
    private void drawSelection() {
        if (selectedTower == null || isGameOver()) return;
        Vector2 pos = selectedTower.getPosition();
        drawRange(pos.x, pos.y, selectedTower.range(), SELECTION_COLOR);
        Gdx.gl.glEnable(GL20.GL_BLEND);
        game.shapes.begin(ShapeType.Filled);
        game.shapes.setColor(SELECTION_COLOR.r, SELECTION_COLOR.g, SELECTION_COLOR.b, 0.35f);
        game.shapes.rect(selectedTower.getCol() * TILE_SIZE, selectedTower.getRow() * TILE_SIZE, TILE_SIZE, TILE_SIZE);
        game.shapes.end();
        Gdx.gl.glDisable(GL20.GL_BLEND);
    }

    /** A translucent disc with a stronger outline. */
    private void drawRange(float cx, float cy, float range, Color color) {
        Gdx.gl.glEnable(GL20.GL_BLEND);
        game.shapes.begin(ShapeType.Filled);
        game.shapes.setColor(color.r, color.g, color.b, 0.12f);
        game.shapes.circle(cx, cy, range, 64);
        game.shapes.end();
        game.shapes.begin(ShapeType.Line);
        game.shapes.setColor(color.r, color.g, color.b, 0.6f);
        game.shapes.circle(cx, cy, range, 64);
        game.shapes.end();
        Gdx.gl.glDisable(GL20.GL_BLEND);
    }

    /** Towers, enemies and projectiles, all in ONE batch begin/end: fewer GPU round-trips. */
    private void drawSprites() {
        game.batch.begin();
        groundEffects.draw(game.batch);
        for (Tower tower : world.getTowers()) drawTower(tower.getType(), tower.getPosition(), tower.getAimDeg());
        for (Enemy enemy : world.getEnemies()) if (!enemy.isFlying()) drawEnemy(enemy);
        for (Projectile projectile : world.getProjectiles()) {
            TextureRegion sprite = regions.get(projectile.getSource().projectileSprite());
            if (projectile.getHit().snareSeconds() > 0) {
                // A thrown net spins and opens up (grows) as it flies.
                float flown = projectile.getPosition().dst(projectile.getOrigin());
                float scale = Math.min(1f, NET_START_SCALE + flown / NET_OPEN_DISTANCE * (1f - NET_START_SCALE));
                drawCentered(sprite, projectile.getPosition(), animTime * NET_SPIN_DEG_PER_SEC, scale);
            } else {
                // Rotated to the flight direction: rockets fly nose-first (their sprite points UP, hence -90).
                drawCentered(sprite, projectile.getPosition(), projectile.getAngleDeg() + SPRITE_UP_OFFSET);
            }
        }
        airEffects.draw(game.batch);
        // Aircraft last, above everything on the ground: first their shadow, then the plane.
        for (Enemy enemy : world.getEnemies()) if (enemy.isFlying()) drawFlyingEnemy(enemy);
        game.batch.end();
    }

    /** A dark, offset copy of the first sprite layer as a ground shadow, then the enemy itself. */
    private void drawFlyingEnemy(Enemy enemy) {
        TextureRegion body = regions.get(enemy.getType().sprites().get(0));
        game.batch.setColor(0f, 0f, 0f, 0.3f);
        Vector2 p = enemy.getPosition();
        game.batch.draw(body, p.x - body.getRegionWidth() / 2f + SHADOW_OFFSET_X, p.y - body.getRegionHeight() / 2f + SHADOW_OFFSET_Y,
                body.getRegionWidth() / 2f, body.getRegionHeight() / 2f, body.getRegionWidth(), body.getRegionHeight(),
                0.9f, 0.9f, enemy.getAngleDeg());
        game.batch.setColor(Color.WHITE);
        drawEnemy(enemy);
    }

    /** Base (fixed) + head (rotated around its body centre). Must be called between batch.begin()/end(). */
    private void drawTower(TowerType type, Vector2 pos, float aimDeg) {
        drawCentered(regions.get(type.baseSprite()), pos, 0f);
        TextureRegion head = regions.get(type.headSprite());
        float w = head.getRegionWidth(), h = head.getRegionHeight();
        float pivotY = type.headPivotY();
        game.batch.draw(head, pos.x - w / 2, pos.y - pivotY, w / 2, pivotY, w, h, 1f, 1f,
                aimDeg + HEAD_ANGLE_OFFSET);
    }

    /**
     * Each sprite layer is drawn centred on the enemy and rotated around its centre to face the direction
     * of travel. Kenney's units face right, which is 0 degrees in libGDX, so no extra offset is needed.
     */
    private void drawEnemy(Enemy enemy) {
        if (enemy.isSlowed()) game.batch.setColor(SLOWED_TINT); // icy blue while slowed by a Frost Tower
        for (String file : enemy.getType().sprites()) {
            drawCentered(regions.get(file), enemy.getPosition(), enemy.getAngleDeg());
        }
        if (enemy.isSnared()) {
            // The net lies over the enemy and fades out during its last moments, as the enemy breaks free.
            float alpha = Math.min(1f, enemy.getSnareSecondsLeft() / NET_FADE_SECONDS);
            game.batch.setColor(1f, 1f, 1f, alpha);
            float tilt = System.identityHashCode(enemy) % 90; // each net lies a bit differently, and stays put
            drawCentered(regions.get(NET_SPRITE), enemy.getPosition(), tilt);
        }
        game.batch.setColor(Color.WHITE);
    }

    private void drawCentered(TextureRegion region, Vector2 pos, float angleDeg) {
        drawCentered(region, pos, angleDeg, 1f);
    }

    private void drawCentered(TextureRegion region, Vector2 pos, float angleDeg, float scale) {
        float w = region.getRegionWidth(), h = region.getRegionHeight();
        game.batch.draw(region, pos.x - w / 2, pos.y - h / 2, w / 2, h / 2, w, h, scale, scale, angleDeg);
    }

    /**
     * In build mode, over a free tile: the tower's level-1 range plus a half-transparent "ghost".
     * Both turn red when the player can't afford it.
     */
    private void drawBuildPreview() {
        if (buildType == null || hoverCol == -1 || isGameOver() || !world.canBuild(hoverCol, hoverRow)) return;
        float cx = hoverCol * TILE_SIZE + TILE_SIZE / 2f, cy = hoverRow * TILE_SIZE + TILE_SIZE / 2f;
        boolean affordable = world.canAfford(buildType.buildCost());

        drawRange(cx, cy, buildType.levels().get(0).range(), affordable ? Color.WHITE : Color.RED);

        game.batch.begin();
        // setColor tints everything drawn next: here 60% opacity, and red if unaffordable.
        if (affordable) game.batch.setColor(1f, 1f, 1f, 0.6f); else game.batch.setColor(1f, 0.3f, 0.3f, 0.6f);
        drawTower(buildType, previewPos.set(cx, cy), 90f);
        game.batch.setColor(Color.WHITE); // the batch is shared: always reset
        game.batch.end();
    }

    /** Small red/green bar above damaged enemies only. */
    private void drawHpBars() {
        game.shapes.begin(ShapeType.Filled);
        for (Enemy enemy : world.getEnemies()) {
            float max = enemy.getType().maxHp();
            if (enemy.getHp() >= max) continue;
            float x = enemy.getPosition().x - HP_BAR_WIDTH / 2, y = enemy.getPosition().y + 26;
            game.shapes.setColor(0.8f, 0.1f, 0.1f, 1f);
            game.shapes.rect(x, y, HP_BAR_WIDTH, HP_BAR_HEIGHT);
            game.shapes.setColor(0.2f, 0.9f, 0.2f, 1f);
            game.shapes.rect(x, y, HP_BAR_WIDTH * Math.max(0f, enemy.getHp() / max), HP_BAR_HEIGHT);
        }
        game.shapes.end();
    }

    // ------------------------------------------------------------------------------- game events

    /**
     * Reacts to what happens in the world with sounds and effects. The world announces, the screen decides
     * how it looks and sounds (observer pattern). An inner class keeps these methods out of GameScreen's API.
     */
    private final class ScreenEvents implements GameEvents {

        @Override
        public void shotFired(Tower tower, Projectile projectile) {
            game.sounds.play(tower.getType().fireSound(), FIRE_SOUND_VOLUME);
            // Flash at the end of the barrel, pointing the way the turret faces.
            float aim = tower.getAimDeg();
            float barrel = tower.getType().barrelLength();
            float tipX = tower.getPosition().x + MathUtils.cosDeg(aim) * barrel;
            float tipY = tower.getPosition().y + MathUtils.sinDeg(aim) * barrel;
            Projectile.Hit hit = projectile.getHit();
            if (hit.snareSeconds() > 0) return; // throwing a net: no muzzle flash
            if (hit.chainCount() > 1) {          // Tesla: an electric spark on the electrode instead of a flame
                airEffects.addCentered(regions.get(FX_SPARK), tipX, tipY, MathUtils.random(360f), 0.12f, 0.4f, 0.8f, 1f, 0f);
                return;
            }
            TextureRegion flash = regions.get(FX_FLASH);
            airEffects.add(flash, tipX, tipY, flash.getRegionWidth() / 2f, FLASH_BASE_Y,
                    aim + HEAD_ANGLE_OFFSET, 0.07f, 0.8f, 1f, 1f, 0.3f);
        }

        @Override
        public void projectileHit(Projectile projectile) {
            Vector2 p = projectile.getPosition();
            Projectile.Hit hit = projectile.getHit();
            if (hit.splashRadius() > 0) {
                // Rocket: a fireball the size of the blast radius, plus a scorch mark.
                game.sounds.play(Sfx.ROCKET_EXPLOSION);
                float scale = hit.splashRadius() / EXPLOSION_IMAGE_RADIUS;
                airEffects.addCentered(regions.get(FX_EXPLOSION), p.x, p.y, MathUtils.random(360f), 0.35f,
                        scale * 0.4f, scale, 1f, 0f);
                groundEffects.addCentered(regions.get(FX_SCORCH), p.x, p.y, MathUtils.random(360f), 3f, 1.3f, 1.3f, 1f, 0f);
            } else if (hit.chainCount() > 1) {
                chainLightning(projectile);
            } else if (hit.snareSeconds() > 0) {
                game.sounds.play(Sfx.NET_HIT);
            } else if (!projectile.getSource().targetsGround()) {
                // Flak: a small burst in the sky (no scorch mark: nothing hits the ground).
                game.sounds.play(Sfx.AIR_BURST);
                airEffects.addCentered(regions.get(FX_EXPLOSION), p.x, p.y, MathUtils.random(360f), 0.25f, 0.25f, 0.6f, 1f, 0f);
            } else {
                game.sounds.play(Sfx.HIT);
                String spark = hit.slowFactor() < 1f ? FX_FROST : FX_SPARK; // icy spark for Frost hits
                airEffects.addCentered(regions.get(spark), p.x, p.y, MathUtils.random(360f), 0.2f, 0.3f, 0.9f, 1f, 0f);
            }
        }

        /**
         * One bolt from the Tesla's electrode through every enemy struck, in order, plus a spark on each.
         * The electrode is where the tower's barrel points: from the origin towards the first enemy.
         */
        private void chainLightning(Projectile projectile) {
            game.sounds.play(Sfx.ZAP);
            List<Enemy> chain = projectile.getChain();
            if (chain.isEmpty()) return;
            Vector2 origin = projectile.getOrigin(), first = chain.get(0).getPosition();
            float aim = MathUtils.atan2(first.y - origin.y, first.x - origin.x);
            float barrel = projectile.getSource().barrelLength();
            float[] points = new float[(chain.size() + 1) * 2];
            points[0] = origin.x + MathUtils.cos(aim) * barrel;
            points[1] = origin.y + MathUtils.sin(aim) * barrel;
            for (int i = 0; i < chain.size(); i++) {
                Vector2 p = chain.get(i).getPosition();
                points[i * 2 + 2] = p.x;
                points[i * 2 + 3] = p.y;
                airEffects.addCentered(regions.get(FX_SPARK), p.x, p.y, MathUtils.random(360f), 0.15f, 0.3f, 0.7f, 1f, 0f);
            }
            lightning.add(points);
        }

        @Override
        public void enemyPushedBack(Enemy enemy) {
            game.sounds.play(Sfx.PUSH);
            Vector2 p = enemy.getPosition();
            airEffects.addCentered(regions.get(FX_RING), p.x, p.y, 0f, 0.35f, 0.4f, 1.3f, 1f, 0f);
        }

        @Override
        public void enemyKilled(Enemy enemy) {
            game.sounds.play(Sfx.EXPLOSION);
            Vector2 p = enemy.getPosition();
            groundEffects.addCentered(regions.get(FX_SCORCH), p.x, p.y, MathUtils.random(360f), 3f, 1f, 1f, 1f, 0f);
            floatText("+" + enemy.getType().reward(), p.x, p.y + 20, UiSkin.GOLD);
        }

        @Override
        public void enemyEscaped(Enemy enemy) {
            game.sounds.play(Sfx.ESCAPED);
            hud.flashLives();
        }

        @Override
        public void towerBuilt(Tower tower) {
            game.sounds.play(Sfx.BUILD);
        }

        @Override
        public void towerUpgraded(Tower tower) {
            game.sounds.play(Sfx.UPGRADE);
        }

        @Override
        public void towerSold(Tower tower, int refund) {
            game.sounds.play(Sfx.SELL);
            floatText("+" + refund, tower.getPosition().x, tower.getPosition().y + 20, UiSkin.GOLD);
        }

        @Override
        public void waveStarted(int waveNumber) {
            game.sounds.playPlain(Sfx.WAVE_START);
        }

        @Override
        public void waveCleared(int waveNumber, int bonus) {
            if (bonus > 0) floatText("Wave cleared  +" + bonus + " gold", TowerDefenseGame.WORLD_WIDTH / 2,
                    MAP_ROWS * TILE_SIZE / 2f, UiSkin.GOLD);
        }

        @Override
        public void gameWon() {
            game.sounds.playPlain(Sfx.VICTORY);
            int stars = game.progress.recordWin(levelInfo.id(), world.getLives(), startingLives); // saved + unlocks next
            gameOverPanel.showWin(levelInfo.name(), stars, world.getLives(), startingLives, hasNextLevel());
        }

        @Override
        public void gameLost() {
            game.sounds.playPlain(Sfx.DEFEAT);
            gameOverPanel.showLoss(levelInfo.name(), world.getWaveNumber(), world.getWaveCount());
        }
    }

    /**
     * A label that rises and fades out, then removes itself from the stage. Built entirely from Scene2D
     * actions: parallel(move, fade) runs both at once, sequence(..., removeActor()) cleans up afterwards.
     */
    private void floatText(String text, float x, float y, Color color) {
        Label label = new Label(text, game.skin);
        label.setColor(color);
        label.setTouchable(Touchable.disabled);
        label.pack();
        label.setPosition(x - label.getWidth() / 2, y);
        label.addAction(Actions.sequence(
                Actions.parallel(Actions.moveBy(0, 36, 0.9f), Actions.fadeOut(0.9f, Interpolation.pow2In)),
                Actions.removeActor()));
        stage.addActor(label);
    }

    @Override
    public void dispose() {
        world.setEvents(null); // no more callbacks into a disposed screen
        if (game.profiler.isEnabled() && debugPanel.isVisible()) game.profiler.disable(); // only if WE turned it on
        super.dispose();       // the stage
        mapRenderer.dispose(); // does NOT dispose game.batch: we passed it in, so the renderer doesn't own it
        level.dispose();       // frees the map and its tileset texture
        atlas.dispose();       // the one sprite texture
    }
}
