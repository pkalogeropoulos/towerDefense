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
import com.badlogic.gdx.maps.tiled.TiledMapTileLayer;
import com.badlogic.gdx.math.Interpolation;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.GdxRuntimeException;
import com.badlogic.gdx.scenes.scene2d.actions.Actions;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.maps.MapLayers;
import io.github.pkalogerop.towerDefense.TowerDefenseGame;
import io.github.pkalogerop.towerDefense.art.Palette;
import io.github.pkalogerop.towerDefense.art.Sprite;
import io.github.pkalogerop.towerDefense.art.SpriteManifest;
import io.github.pkalogerop.towerDefense.art.Sprites;
import io.github.pkalogerop.towerDefense.audio.SoundBank.Sfx;
import io.github.pkalogerop.towerDefense.effects.CloudShadows;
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
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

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
    private static final float HP_BAR_HEIGHT = 5f;
    /** Range circles: a dashed edge of this many dashes (and as many gaps), this thick. */
    private static final int RANGE_DASHES = 36;
    private static final float RANGE_EDGE_WIDTH = 2f;
    /** The glow ring at a selected tower's foot: radius, and its height share (the tilted camera squashes it). */
    private static final float SELECTION_RADIUS = 40f;
    /** An enemy hit by a shot flashes white for this long (seconds), fading out. */
    private static final float HIT_FLASH_SECONDS = 0.12f;
    private static final float HIT_FLASH_ALPHA = 0.75f;
    /** Screen shake: a Rocket blast, and the death of a boss (an enemy that can't be pushed back). */
    private static final float SHAKE_BLAST = 3f, SHAKE_BLAST_SECONDS = 0.2f;
    private static final float SHAKE_BOSS = 7f, SHAKE_BOSS_SECONDS = 0.4f;

    /** The muzzle-flash image points UP; libGDX's angle 0 points right. */
    private static final float FLASH_ANGLE_OFFSET = -90f;
    /**
     * The 3D sprites are seen from a tilted camera ("3/4 view", see assets-src/render.json): heights show as
     * an upward shift on screen. Aircraft are drawn this many units above their map position, with their
     * shadow on the ground below: the gap is what makes them look airborne.
     */
    private static final float FLY_HEIGHT = 34f;
    /** Where an aircraft's shadow falls from its map position (sun from the top left). */
    private static final float FLY_SHADOW_OFFSET_X = 8f;
    private static final float FLY_SHADOW_OFFSET_Y = -6f;
    /**
     * Fallback for heads without a measured muzzle (old 2D heads): the head's middle, this high above the top of
     * its tower body. Rendered heads carry the exact point where their barrel ends (see {@link #muzzle}).
     */
    private static final float HEAD_MIDDLE = 10f;
    /** Height of a ground enemy's middle: where shots hit it. */
    private static final float BODY_MIDDLE = 10f;
    /** Barrels foreshorten when pointing up or down the screen: cos(35 degrees), the camera tilt. */
    private static final float TILT_COS = 0.82f;
    /** In the build preview the head faces down-right, towards the viewer. */
    private static final float PREVIEW_AIM_DEG = -45f;
    /** Back to front: things further up the screen (bigger y) are drawn first, so nearer ones overlap them. */
    private static final Comparator<Object> BACK_TO_FRONT = Comparator.comparingDouble(o -> -depthY(o));
    /**
     * Enemies slowed by a Frost tower get a frosty glaze: their sprite drawn again in this icy white, ADDED on
     * top at this strength, for as long as the slow lasts. Brightening (not darkening) keeps them readable.
     */
    private static final Color FROST_GLAZE = new Color(0.85f, 0.95f, 1f, 1f);
    private static final float FROST_GLAZE_ALPHA = 0.8f;
    /** The glaze shimmers a little (plus or minus this much, this many times per second) so it catches the eye. */
    private static final float FROST_SHIMMER = 0.12f, FROST_SHIMMER_SPEED = 2.5f;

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
    private static final String FX_CLOUD = "fx_cloud";
    /** Drifting cloud shadows over the map: on/off, how many, how dark. */
    private static final boolean CLOUD_SHADOWS = true;
    private static final int CLOUD_COUNT = 3;
    private static final float CLOUD_ALPHA = 0.11f;
    /** The map's frame: a soft darkening this wide along the edges, this dark at the very edge. */
    private static final float VIGNETTE_WIDTH = 60f, VIGNETTE_ALPHA = 0.2f;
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
    /**
     * The flash flame's rounded base is 14 units above the bottom of its image: that point sits on the barrel end.
     * In the image's own pixels (it has FLAT_TEXELS_PER_UNIT pixels per unit), which is how effects take pivots.
     */
    private static final float FLASH_BASE_Y = 14f * Sprites.FLAT_TEXELS_PER_UNIT;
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

    /**
     * One texture holding every sprite, plus where each one is. This screen loaded it, so it disposes it.
     * Drawing only from this texture lets the SpriteBatch draw all sprites without switching textures.
     */
    private final TextureAtlas atlas;
    /** Effect images by name, looked up once (findRegion searches a list, too slow for every frame). */
    private final Map<String, TextureRegion> regions = new HashMap<>();
    /** Towers, enemies and projectiles: 3D-rendered sprites (with angle frames) and older 2D ones. */
    private final Sprites sprites;
    /** Map layers drawn as tiles: all but the decorations, which are drawn as standing sprites instead. */
    private final int[] tileLayers;
    /** Towers, ground enemies and decorations of this frame, sorted back to front (reused, no garbage per frame). */
    private final List<Object> depthSorted = new ArrayList<>();
    /**
     * Where each flying shot appeared: its tower's muzzle, as an offset from the tower's map position (the shot's
     * own starting point). Weak keys: finished shots drop out by themselves.
     */
    private final Map<Projectile, Vector2> shotStart = new WeakHashMap<>();
    /** Reused for the offset of the shot being drawn. */
    private final Vector2 shotOffset = new Vector2();
    /** Seconds of white flash left per enemy that was just hit (weak keys: dead enemies drop out). */
    private final Map<Enemy, Float> hitFlash = new WeakHashMap<>();
    /** Screen shake: strength in world units, time left and total time of the current shake. */
    private float shakeStrength, shakeTime, shakeDuration;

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
    /** Cloud shadows drifting over the map (seeded by the level: the same sky every time). */
    private final CloudShadows clouds;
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
        tileLayers = tileLayers(level);
        clouds = new CloudShadows(levelIndex, CLOUD_COUNT, MAP_COLS * TILE_SIZE, MAP_ROWS * TILE_SIZE);

        atlas = new TextureAtlas(ATLAS_FILE);
        sprites = new Sprites(atlas, SpriteManifest.load(Gdx.files.internal(SpriteManifest.FILE)));
        List<String> names = new ArrayList<>();
        for (EnemyType type : game.content.enemies()) {
            if (type.trailSprite() != null) names.add(type.trailSprite());
        }
        names.addAll(List.of(FX_FLASH, FX_SPARK, FX_SCORCH, FX_EXPLOSION, FX_FROST, FX_RING, FX_DUST, FX_CLOUD, NET_SPRITE));
        try {
            for (String name : names) {
                TextureRegion region = atlas.findRegion(name);
                if (region == null) {
                    throw new GdxRuntimeException(ATLAS_FILE + " has no sprite '" + name
                            + "' (add assets-raw/sprites/" + name + ".png and run gradlew packTextures)");
                }
                regions.put(name, region);
            }
            // Look every sprite up now, so a missing one fails here with a clear message, not mid-game.
            for (TowerType type : game.content.towers()) {
                for (int level = 1; level <= type.levels().size(); level++) sprites.towerBody(type.baseSprite(), level);
                sprites.get(type.headSprite());
                sprites.get(type.projectileSprite());
            }
            for (EnemyType type : game.content.enemies()) type.sprites().forEach(sprites::get);
            for (Level.Decor d : level.getDecor()) sprites.get(d.sprite());
        } catch (RuntimeException e) {
            atlas.dispose();
            throw e;
        }

        // UI. Method references (this::upgradeSelected) are passed as the buttons' callbacks.
        hud = new Hud(game.skin, world::startNextWave, this::toggleSpeed, this::pause);
        shopPanel = new ShopPanel(game.skin, game.content.towers(), sprites, this::toggleBuildMode,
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
        float y = enemy.getPosition().y + MathUtils.sinDeg(enemy.getAngleDeg()) * ahead + flyHeight(enemy);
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
            updateFeedback(delta * speed);
            clouds.update(delta * speed);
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
        float shakeX = 0, shakeY = 0;
        if (shakeTime > 0) { // nudge the camera at random, less and less as the shake ends
            float k = shakeStrength * shakeTime / shakeDuration;
            shakeX = MathUtils.random(-k, k);
            shakeY = MathUtils.random(-k, k);
            setCameraOffset(shakeX, shakeY);
        }
        drawGround();

        drawRoadMarks();
        drawGridAndHover();
        if (showPath) drawPath();
        drawSelection();
        drawSprites();
        lightning.draw(game.shapes);
        drawBuildPreview();
        drawHpBars();
        if (shakeX != 0 || shakeY != 0) setCameraOffset(-shakeX, -shakeY); // back, for the next frame and the UI
        drawMapFrame(); // after the shake: the frame stays put
    }

    /**
     * Frames the map: a soft darkening along its edges (the corners, where two edges overlap, darkest), which
     * keeps the eye on the action, and a thin navy line where the map meets the HUD.
     */
    private void drawMapFrame() {
        float w = MAP_COLS * TILE_SIZE, h = MAP_ROWS * TILE_SIZE, v = VIGNETTE_WIDTH;
        Color dark = new Color(Palette.NAVY.r, Palette.NAVY.g, Palette.NAVY.b, VIGNETTE_ALPHA);
        Color clear = new Color(Palette.NAVY.r, Palette.NAVY.g, Palette.NAVY.b, 0f);
        Gdx.gl.glEnable(GL20.GL_BLEND);
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        game.shapes.begin(ShapeType.Filled);
        // Corner colours: bottom-left, bottom-right, top-right, top-left.
        game.shapes.rect(0, 0, v, h, dark, clear, clear, dark);         // left
        game.shapes.rect(w - v, 0, v, h, clear, dark, dark, clear);     // right
        game.shapes.rect(0, 0, w, v, dark, dark, clear, clear);         // bottom
        game.shapes.rect(0, h - v, w, v, clear, clear, dark, dark);     // top
        game.shapes.setColor(Palette.NAVY);
        game.shapes.rect(0, h - 2, w, 2);                               // the line under the HUD
        game.shapes.end();
        Gdx.gl.glDisable(GL20.GL_BLEND);
    }

    /** Moves the world camera by (dx, dy) and points the batch and shape renderer at it. */
    private void setCameraOffset(float dx, float dy) {
        camera.position.add(dx, dy, 0);
        camera.update();
        game.batch.setProjectionMatrix(camera.combined);
        game.shapes.setProjectionMatrix(camera.combined);
    }

    /** Hit flashes fade and the screen shake calms down, at game speed. */
    private void updateFeedback(float delta) {
        hitFlash.replaceAll((enemy, left) -> left - delta);
        hitFlash.values().removeIf(left -> left <= 0);
        shakeTime = Math.max(0, shakeTime - delta);
    }

    /** Starts a screen shake, unless a stronger one is already running. */
    private void shake(float strength, float seconds) {
        float current = shakeTime > 0 ? shakeStrength * shakeTime / shakeDuration : 0;
        if (strength < current) return;
        shakeStrength = strength;
        shakeTime = shakeDuration = seconds;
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
            Color c = mark.exit() ? Palette.CORAL : Palette.CREAM;
            game.shapes.setColor(c.r, c.g, c.b, alpha);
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
            float x = hoverCol * TILE_SIZE, y = hoverRow * TILE_SIZE;
            game.shapes.begin(ShapeType.Filled);
            game.shapes.setColor(Palette.CORAL.r, Palette.CORAL.g, Palette.CORAL.b, 0.3f);
            game.shapes.rect(x, y, TILE_SIZE, TILE_SIZE);
            game.shapes.setColor(Palette.CORAL.r, Palette.CORAL.g, Palette.CORAL.b, 0.9f);
            game.shapes.rectLine(x + 1, y + 1, x + TILE_SIZE - 1, y + 1, 2f); // a coral frame
            game.shapes.rectLine(x + TILE_SIZE - 1, y + 1, x + TILE_SIZE - 1, y + TILE_SIZE - 1, 2f);
            game.shapes.rectLine(x + TILE_SIZE - 1, y + TILE_SIZE - 1, x + 1, y + TILE_SIZE - 1, 2f);
            game.shapes.rectLine(x + 1, y + TILE_SIZE - 1, x + 1, y + 1, 2f);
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

    /** The selected tower: its current range, and a golden glow ring around its foot. */
    private void drawSelection() {
        if (selectedTower == null || isGameOver()) return;
        Vector2 pos = selectedTower.getPosition();
        drawRange(pos.x, pos.y, selectedTower.range(), Palette.CREAM, Palette.NAVY);
        Gdx.gl.glEnable(GL20.GL_BLEND);
        game.shapes.begin(ShapeType.Filled);
        float w = SELECTION_RADIUS * 2, h = w * TILT_COS; // a circle on the ground, seen at the camera's tilt
        game.shapes.setColor(Palette.GOLD.r, Palette.GOLD.g, Palette.GOLD.b, 0.35f);
        game.shapes.ellipse(pos.x - w / 2, pos.y - h / 2, w, h, 40);
        game.shapes.setColor(Palette.GOLD.r, Palette.GOLD.g, Palette.GOLD.b, 0.5f);
        game.shapes.ellipse(pos.x - w * 0.4f, pos.y - h * 0.4f, w * 0.8f, h * 0.8f, 40);
        game.shapes.end();
        Gdx.gl.glDisable(GL20.GL_BLEND);
    }

    /** A soft translucent disc with a dashed edge, like a chalk circle on the ground. */
    private void drawRange(float cx, float cy, float range, Color fill, Color edge) {
        Gdx.gl.glEnable(GL20.GL_BLEND);
        game.shapes.begin(ShapeType.Filled);
        game.shapes.setColor(fill.r, fill.g, fill.b, 0.16f);
        game.shapes.circle(cx, cy, range, 64);
        game.shapes.setColor(edge.r, edge.g, edge.b, 0.75f);
        float step = MathUtils.PI2 / (RANGE_DASHES * 2);
        for (int i = 0; i < RANGE_DASHES * 2; i += 2) { // every other piece of the circle: dash, gap, dash...
            float a0 = i * step, a1 = (i + 1) * step;
            game.shapes.rectLine(cx + MathUtils.cos(a0) * range, cy + MathUtils.sin(a0) * range,
                    cx + MathUtils.cos(a1) * range, cy + MathUtils.sin(a1) * range, RANGE_EDGE_WIDTH);
        }
        game.shapes.end();
        Gdx.gl.glDisable(GL20.GL_BLEND);
    }

    /**
     * Towers, enemies and projectiles, all in ONE batch begin/end: fewer GPU round-trips.
     *
     * <p>Seen from a tilted camera, a tall tower further down the screen must cover what stands behind it, so
     * towers and ground enemies are drawn back to front (by map y). Shots fly above them, then the air
     * effects, then the aircraft (their shadows were drawn on the ground first).
     */
    private void drawSprites() {
        game.batch.begin();
        groundEffects.draw(game.batch);
        for (Enemy enemy : world.getEnemies()) if (enemy.isFlying()) drawFlyerShadow(enemy);

        depthSorted.clear();
        depthSorted.addAll(level.getDecor());
        depthSorted.addAll(world.getTowers());
        for (Enemy enemy : world.getEnemies()) if (!enemy.isFlying()) depthSorted.add(enemy);
        depthSorted.sort(BACK_TO_FRONT);
        for (Object o : depthSorted) {
            if (o instanceof Tower t) drawTower(t.getType(), t.getLevel(), t.getPosition(), t.getAimDeg());
            else if (o instanceof Level.Decor d) drawDecor(d);
            else drawEnemy((Enemy) o);
        }

        for (Projectile projectile : world.getProjectiles()) {
            Sprite sprite = sprites.get(projectile.getSource().projectileSprite());
            Vector2 p = projectile.getPosition();
            shotOffset(projectile, shotOffset);
            float x = p.x + shotOffset.x, y = p.y + shotOffset.y;
            if (projectile.getHit().snareSeconds() > 0) {
                // A thrown net spins and opens up (grows) as it flies.
                float flown = p.dst(projectile.getOrigin());
                float scale = Math.min(1f, NET_START_SCALE + flown / NET_OPEN_DISTANCE * (1f - NET_START_SCALE));
                sprite.draw(game.batch, x, y, animTime * NET_SPIN_DEG_PER_SEC, scale);
            } else {
                sprite.draw(game.batch, x, y, projectile.getAngleDeg()); // nose-first
            }
        }
        airEffects.draw(game.batch);
        for (Enemy enemy : world.getEnemies()) if (enemy.isFlying()) drawEnemy(enemy);
        if (CLOUD_SHADOWS) clouds.draw(game.batch, regions.get(FX_CLOUD), CLOUD_ALPHA);
        game.batch.end();
    }

    /** Map y of something in the depth-sorted list: its ground point. */
    private static float depthY(Object o) {
        if (o instanceof Tower t) return t.getPosition().y;
        if (o instanceof Level.Decor d) return d.row() * TILE_SIZE + TILE_SIZE / 2f;
        return ((Enemy) o).getPosition().y;
    }

    /** Indexes of the map's tile layers to draw as tiles: every tile layer except the decorations. */
    private static int[] tileLayers(Level level) {
        MapLayers layers = level.getMap().getLayers();
        List<Integer> keep = new ArrayList<>();
        for (int i = 0; i < layers.size(); i++) {
            if (!(layers.get(i) instanceof TiledMapTileLayer)) continue; // e.g. the path objects
            if (!Level.DECOR_LAYER.equals(layers.get(i).getName()) || level.getDecor().isEmpty()) keep.add(i);
        }
        return keep.stream().mapToInt(Integer::intValue).toArray();
    }

    /**
     * The map's ground: every tile drawn into its 64 x 64 cell. The tileset's images have more pixels than that
     * (sharp on big screens), so they are drawn at the grid size, not at their pixel size, which is what libGDX's
     * own map renderer would do.
     */
    private void drawGround() {
        MapLayers layers = level.getMap().getLayers();
        game.batch.begin();
        for (int index : tileLayers) {
            TiledMapTileLayer layer = (TiledMapTileLayer) layers.get(index);
            for (int row = 0; row < MAP_ROWS; row++) {
                for (int col = 0; col < MAP_COLS; col++) {
                    TiledMapTileLayer.Cell cell = layer.getCell(col, row);
                    if (cell == null || cell.getTile() == null) continue;
                    game.batch.draw(cell.getTile().getTextureRegion(), col * TILE_SIZE, row * TILE_SIZE, TILE_SIZE, TILE_SIZE);
                }
            }
        }
        game.batch.end();
    }

    /**
     * A decoration, standing on its tile. Each tile turns its decoration by a different quarter turn (fixed per
     * tile), so a row of the same tree doesn't look copy-pasted.
     */
    private void drawDecor(Level.Decor d) {
        float angle = 90f * ((d.col() * 7 + d.row() * 3) % 4);
        sprites.get(d.sprite()).draw(game.batch, d.col() * TILE_SIZE + TILE_SIZE / 2f, d.row() * TILE_SIZE + TILE_SIZE / 2f, angle);
    }

    /** An aircraft's soft shadow on the ground, a little down-right of it (sun from the top left). */
    private void drawFlyerShadow(Enemy enemy) {
        Sprite shadow = sprites.shadowOf(enemy.getType().sprites().get(0));
        if (shadow == null) return;
        Vector2 p = enemy.getPosition();
        shadow.draw(game.batch, p.x + FLY_SHADOW_OFFSET_X, p.y + FLY_SHADOW_OFFSET_Y, enemy.getAngleDeg());
    }

    /** Body for the tower's level, with the head on top of it, facing {@code aimDeg}. Between batch.begin()/end(). */
    private void drawTower(TowerType type, int level, Vector2 pos, float aimDeg) {
        Sprite body = sprites.towerBody(type.baseSprite(), level);
        body.draw(game.batch, pos.x, pos.y, 0f);
        sprites.get(type.headSprite()).draw(game.batch, pos.x, pos.y + body.top(), aimDeg);
    }

    /** Each sprite layer, facing the direction of travel (aircraft lifted above their shadow). */
    private void drawEnemy(Enemy enemy) {
        Vector2 p = enemy.getPosition();
        float y = p.y + flyHeight(enemy);
        for (String name : enemy.getType().sprites()) sprites.get(name).draw(game.batch, p.x, y, enemy.getAngleDeg());
        float glaze = enemy.isSlowed() // slowed by a Frost tower: frosty white, gently shimmering
                ? FROST_GLAZE_ALPHA + FROST_SHIMMER * MathUtils.sin(animTime * FROST_SHIMMER_SPEED * MathUtils.PI2) : 0f;
        Float flash = hitFlash.get(enemy);
        float hit = flash != null ? HIT_FLASH_ALPHA * flash / HIT_FLASH_SECONDS : 0f; // just hit: a white flash
        if (glaze > 0 || hit > 0) {
            // The same sprite again, ADDED on top: additive blending brightens it towards the colour.
            game.batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE);
            if (glaze > 0) drawLayersAgain(enemy, p.x, y, FROST_GLAZE.r, FROST_GLAZE.g, FROST_GLAZE.b, glaze);
            if (hit > 0) drawLayersAgain(enemy, p.x, y, 1f, 1f, 1f, hit);
            game.batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
            game.batch.setColor(Color.WHITE);
        }
        if (enemy.isSnared()) {
            // The net lies over the enemy and fades out during its last moments, as the enemy breaks free.
            float alpha = Math.min(1f, enemy.getSnareSecondsLeft() / NET_FADE_SECONDS);
            game.batch.setColor(1f, 1f, 1f, alpha);
            float tilt = System.identityHashCode(enemy) % 90; // each net lies a bit differently, and stays put
            TextureRegion net = regions.get(NET_SPRITE);
            float w = net.getRegionWidth() / (float) Sprites.FLAT_TEXELS_PER_UNIT;
            float h = net.getRegionHeight() / (float) Sprites.FLAT_TEXELS_PER_UNIT;
            game.batch.draw(net, p.x - w / 2, p.y + BODY_MIDDLE - h / 2, w / 2, h / 2, w, h, 1f, 1f, tilt);
        }
        game.batch.setColor(Color.WHITE);
    }

    /** Draws the enemy's sprite layers once more in the given colour (for the additive glaze and flash). */
    private void drawLayersAgain(Enemy enemy, float x, float y, float r, float g, float b, float a) {
        game.batch.setColor(r, g, b, a);
        for (String name : enemy.getType().sprites()) sprites.get(name).draw(game.batch, x, y, enemy.getAngleDeg());
    }

    /** How far above its map position an enemy is drawn: aircraft fly, everything else is on the ground. */
    private static float flyHeight(Enemy enemy) {
        return enemy.isFlying() ? FLY_HEIGHT : 0f;
    }

    /** Height of an enemy's middle above its map position: where shots hit it and effects appear. */
    private static float hitHeight(Enemy enemy) {
        return enemy.isFlying() ? FLY_HEIGHT : BODY_MIDDLE;
    }

    /**
     * Where the tower's barrel ends right now, as an offset from its map position: the head sits on the body's
     * top, and the measured muzzle point turns with the head (shorter up and down the screen, as the tilted
     * camera sees it).
     */
    private Vector2 muzzle(Tower tower, Vector2 out) {
        float top = sprites.towerBody(tower.getType().baseSprite(), tower.getLevel()).top();
        Sprite head = sprites.get(tower.getType().headSprite());
        float aim = tower.getAimDeg();
        if (head.hasMuzzle()) {
            head.muzzle(aim, TILT_COS, out);
            return out.add(0, top);
        }
        float barrel = tower.getType().barrelLength();
        return out.set(MathUtils.cosDeg(aim) * barrel, top + HEAD_MIDDLE + MathUtils.sinDeg(aim) * barrel * TILT_COS);
    }

    /**
     * Where a shot is drawn, as an offset from its map position: it appears at its tower's muzzle and glides to
     * its target's middle (down to a ground enemy, up to an aircraft) as it covers the distance.
     */
    private Vector2 shotOffset(Projectile projectile, Vector2 out) {
        Vector2 start = shotStart.get(projectile);
        float flown = projectile.getPosition().dst(projectile.getOrigin());
        float left = projectile.getPosition().dst(projectile.getTarget().getPosition());
        float done = flown + left > 0 ? flown / (flown + left) : 1f;
        float sx = start == null ? 0 : start.x, sy = start == null ? 0 : start.y;
        float end = hitHeight(projectile.getTarget());
        return out.set(sx * (1 - done), sy + (end - sy) * done);
    }

    /**
     * In build mode, over a free tile: the tower's level-1 range plus a half-transparent "ghost".
     * Both turn red when the player can't afford it.
     */
    private void drawBuildPreview() {
        if (buildType == null || hoverCol == -1 || isGameOver() || !world.canBuild(hoverCol, hoverRow)) return;
        float cx = hoverCol * TILE_SIZE + TILE_SIZE / 2f, cy = hoverRow * TILE_SIZE + TILE_SIZE / 2f;
        boolean affordable = world.canAfford(buildType.buildCost());

        drawRange(cx, cy, buildType.levels().get(0).range(), affordable ? Palette.CREAM : Palette.CORAL,
                affordable ? Palette.NAVY : Palette.CORAL);

        game.batch.begin();
        // setColor tints everything drawn next: here 60% opacity, and red if unaffordable.
        if (affordable) game.batch.setColor(1f, 1f, 1f, 0.6f); else game.batch.setColor(1f, 0.45f, 0.4f, 0.6f);
        drawTower(buildType, 1, previewPos.set(cx, cy), PREVIEW_AIM_DEG);
        game.batch.setColor(Color.WHITE); // the batch is shared: always reset
        game.batch.end();
    }

    /**
     * A small bar above damaged enemies only: navy outline, slate background, and health that turns from green
     * to yellow to coral as it runs out.
     */
    private void drawHpBars() {
        game.shapes.begin(ShapeType.Filled);
        for (Enemy enemy : world.getEnemies()) {
            float max = enemy.getType().maxHp();
            if (enemy.getHp() >= max) continue;
            float share = Math.max(0f, enemy.getHp() / max);
            float x = enemy.getPosition().x - HP_BAR_WIDTH / 2, y = enemy.getPosition().y + flyHeight(enemy) + 28;
            game.shapes.setColor(Palette.NAVY);
            game.shapes.rect(x - 1, y - 1, HP_BAR_WIDTH + 2, HP_BAR_HEIGHT + 2);
            game.shapes.setColor(Palette.SLATE);
            game.shapes.rect(x, y, HP_BAR_WIDTH, HP_BAR_HEIGHT);
            game.shapes.setColor(Palette.health(share));
            game.shapes.rect(x, y, HP_BAR_WIDTH * share, HP_BAR_HEIGHT);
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
            // The shot appears at the end of the barrel, and so does the flash, pointing the way the turret faces.
            Vector2 tip = muzzle(tower, new Vector2());
            shotStart.put(projectile, tip);
            float aim = tower.getAimDeg();
            float tipX = tower.getPosition().x + tip.x, tipY = tower.getPosition().y + tip.y;
            Projectile.Hit hit = projectile.getHit();
            if (hit.snareSeconds() > 0) return; // throwing a net: no muzzle flash
            if (hit.chainCount() > 1) {          // Tesla: an electric spark on the electrode instead of a flame
                airEffects.addCentered(regions.get(FX_SPARK), tipX, tipY, MathUtils.random(360f), 0.12f, 0.4f, 0.8f, 1f, 0f);
                return;
            }
            TextureRegion flash = regions.get(FX_FLASH);
            airEffects.add(flash, tipX, tipY, flash.getRegionWidth() / 2f, FLASH_BASE_Y,
                    aim + FLASH_ANGLE_OFFSET, 0.07f, 0.8f, 1f, 1f, 0.3f);
        }

        @Override
        public void projectileHit(Projectile projectile) {
            Vector2 p = projectile.getPosition();
            float hy = p.y + shotOffset(projectile, shotOffset).y; // where the shot is drawn: on its target, not on the ground
            Projectile.Hit hit = projectile.getHit();
            flashHit(projectile);
            if (hit.splashRadius() > 0) {
                shake(SHAKE_BLAST, SHAKE_BLAST_SECONDS);
                // Rocket: a fireball the size of the blast radius, plus a scorch mark.
                game.sounds.play(Sfx.ROCKET_EXPLOSION);
                float scale = hit.splashRadius() / EXPLOSION_IMAGE_RADIUS;
                airEffects.addCentered(regions.get(FX_EXPLOSION), p.x, hy, MathUtils.random(360f), 0.35f,
                        scale * 0.4f, scale, 1f, 0f);
                groundEffects.addCentered(regions.get(FX_SCORCH), p.x, p.y, MathUtils.random(360f), 3f, 1.3f, 1.3f, 1f, 0f);
            } else if (hit.chainCount() > 1) {
                chainLightning(projectile);
            } else if (hit.snareSeconds() > 0) {
                game.sounds.play(Sfx.NET_HIT);
            } else if (!projectile.getSource().targetsGround()) {
                // Flak: a small burst in the sky (no scorch mark: nothing hits the ground).
                game.sounds.play(Sfx.AIR_BURST);
                airEffects.addCentered(regions.get(FX_EXPLOSION), p.x, hy, MathUtils.random(360f), 0.25f, 0.25f, 0.6f, 1f, 0f);
            } else {
                game.sounds.play(Sfx.HIT);
                String spark = hit.slowFactor() < 1f ? FX_FROST : FX_SPARK; // icy spark for Frost hits
                airEffects.addCentered(regions.get(spark), p.x, hy, MathUtils.random(360f), 0.2f, 0.3f, 0.9f, 1f, 0f);
            }
        }

        /** One bolt from the Tesla's electrode (its muzzle) through every enemy struck, in order, plus a spark on each. */
        private void chainLightning(Projectile projectile) {
            game.sounds.play(Sfx.ZAP);
            List<Enemy> chain = projectile.getChain();
            if (chain.isEmpty()) return;
            Vector2 origin = projectile.getOrigin();
            Vector2 tip = shotStart.getOrDefault(projectile, Vector2.Zero); // the electrode, as the shot was fired
            float[] points = new float[(chain.size() + 1) * 2];
            points[0] = origin.x + tip.x;
            points[1] = origin.y + tip.y;
            for (int i = 0; i < chain.size(); i++) {
                Enemy struck = chain.get(i);
                Vector2 p = struck.getPosition();
                float y = p.y + hitHeight(struck);
                points[i * 2 + 2] = p.x;
                points[i * 2 + 3] = y;
                airEffects.addCentered(regions.get(FX_SPARK), p.x, y, MathUtils.random(360f), 0.15f, 0.3f, 0.7f, 1f, 0f);
            }
            lightning.add(points);
        }

        @Override
        public void enemyPushedBack(Enemy enemy) {
            game.sounds.play(Sfx.PUSH);
            Vector2 p = enemy.getPosition();
            airEffects.addCentered(regions.get(FX_RING), p.x, p.y, 0f, 0.35f, 0.4f, 1.3f, 1f, 0f);
        }

        /** Everyone the shot hurt flashes white: its target, everyone in a blast, every link of a chain. */
        private void flashHit(Projectile projectile) {
            Projectile.Hit hit = projectile.getHit();
            if (hit.splashRadius() > 0) {
                for (Enemy e : world.getEnemies()) {
                    if (projectile.getSource().canTarget(e) && e.getPosition().dst(projectile.getPosition()) <= hit.splashRadius()) {
                        hitFlash.put(e, HIT_FLASH_SECONDS);
                    }
                }
            } else if (!projectile.getChain().isEmpty()) {
                for (Enemy e : projectile.getChain()) hitFlash.put(e, HIT_FLASH_SECONDS);
            } else if (projectile.hasHit()) {
                hitFlash.put(projectile.getTarget(), HIT_FLASH_SECONDS);
            }
        }

        @Override
        public void enemyKilled(Enemy enemy) {
            if (enemy.getType().knockbackImmune()) shake(SHAKE_BOSS, SHAKE_BOSS_SECONDS); // a boss goes down
            game.sounds.play(Sfx.EXPLOSION);
            Vector2 p = enemy.getPosition();
            groundEffects.addCentered(regions.get(FX_SCORCH), p.x, p.y, MathUtils.random(360f), 3f, 1f, 1f, 1f, 0f);
            floatText("+" + enemy.getType().reward(), p.x, p.y + flyHeight(enemy) + 20, UiSkin.GOLD);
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
        level.dispose();       // frees the map and its tileset texture
        atlas.dispose();       // the one sprite texture
    }
}
