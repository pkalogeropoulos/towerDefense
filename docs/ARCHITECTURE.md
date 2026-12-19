# Architecture

How the code is organised, and the reasons behind the main decisions. Package names are relative to
`io.github.pkalogerop.towerDefense`.

## Modules

| Gradle module | Contents |
|---|---|
| `core` | The whole game. Depends only on libGDX (plus FreeType), so it could run on other platforms. |
| `lwjgl3` | The desktop launcher: `Lwjgl3Launcher` opens the window and starts `TowerDefenseGame`. Also holds packaging (Construo) settings. |
| `tools` | Development tools, never shipped. `tools.sprites.SpriteRenderer` (`gradlew renderSprites`) renders 3D models into 2D sprites in our own style, see below. |

## Big picture: model, view, data

```text
 assets/data/*.json ──► data.ContentLoader ──► records (TowerType, EnemyType, LevelData, ...)
                                                     │
 Tiled map (.tmx) ────► world.Level ─────────────────┤
                                                     ▼
              input ──► screens.GameScreen ──► world.GameWorld  (rules, state)
                         (view + UI state)  ◄── GameEvents       (what happened)
                              │
                              ▼
            draw: map, sprites, effects, Scene2D UI; play sounds
```

- **Model (`world`)**: `GameWorld` owns enemies, towers, projectiles, gold, lives, waves and the game state
  (`BETWEEN_WAVES`, `WAVE_RUNNING`, `WON`, `LOST`). It knows nothing about screens, textures, input or sound,
  which is why almost all rules are covered by plain JUnit tests.
- **View (`screens`, `ui`, `effects`, `audio`)**: `GameScreen` turns input into calls on the world, calls
  `world.update(delta)` every frame, and draws what the world contains. Interface state (build mode, selected
  tower, pause, speed) lives here, not in the world, because it is about the UI, not the rules.
- **Data (`data`)**: every gameplay number comes from JSON, validated on load (see below).

## The frame (`screens.BaseScreen.render`)

1. Clear the window, apply the `FitViewport`, set the batch/shape projection to world units.
2. `update(dt)`: game logic. `dt` is capped at 0.05 s so a stalled frame (e.g. dragging the window)
   can't make enemies jump through corners.
3. `draw()`: the game world.
4. `stage.act(dt)` and `stage.draw()`: the Scene2D UI, on top.
5. `afterFrame()`: e.g. read and reset the GL profiler for the F3 overlay.

**Virtual resolution**: the game always works in a 1280×720 world (`TowerDefenseGame.WORLD_WIDTH/HEIGHT`).
`FitViewport` scales it to any window and adds black bars when the aspect ratio differs. The map is
20×10 tiles of 64 units (1280×640); the 80 units above it are the HUD.

**Frame-rate independence**: every movement is `speed * delta`. Enemies and projectiles carry leftover
distance past waypoints, and timers (spawns, tower cooldowns) use `timer += interval`, so speeds and rates
stay exact at any frame rate. 2× speed runs two normal steps per frame rather than one step of `2 * delta`.

## Game rules worth knowing

- **Paths**: `world.Path` stores a route's waypoints and the cumulative length at each one. An enemy's place
  on its route is a single number, its distance travelled; `Path.pointAt` and `angleAt` turn it into a
  position and facing. Moving is `distance += speed * slowFactor * delta`; knockback slides the distance
  back over a few frames (ease-out, `Enemy.PUSH_EASE`), during which the enemy doesn't walk. Corners need no
  special case. A map can have several named paths (`Level.getPaths()`); each wave
  group chooses one, and `GameWorld` rejects unknown names when the level starts.
- **Targeting**: towers pick, among the enemies in range they *can* target (`TowerType.canTarget`: ground,
  air or both), the one with the **least distance remaining** (`Enemy.getDistanceRemaining`), i.e. the most
  urgent. Range checks use squared distances (`dst2`) to avoid square roots.
  *Why not "walked furthest"?* That was the original rule, and it is identical on a single path. On Sky Lane
  (42-tile road, 21-tile air lane) it made anti-air towers shoot troopers mid-road while a bomber two tiles
  from its exit flew past. `MechanicsTest.towersTargetTheEnemyClosestToItsExitEvenOnDifferentPaths` keeps it fixed.
- **Hit effects** travel with the shot as a `Projectile.Hit` record (damage, splash radius, slow, knockback,
  chain, snare), fixed when fired. On impact: damage minus armor (at least 1); splash damages every targetable
  enemy in the radius; a chain jumps from enemy to nearest enemy and records them in `Projectile.getChain()`
  for the view; the strongest slow wins (no stacking); knockback and snares are each followed by an immunity
  window (2 s and 1 s) so a wave can't be held forever.
- **Lightning** (`effects.Lightning`) is drawn with the `ShapeRenderer`, not sprites: each segment of the chain
  is split into pieces whose middle points jitter sideways, re-rolled every frame so the bolt crackles.
- **Turning**: turrets rotate at the type's `turnSpeed`, the shortest way round, and only fire when within
  `Tower.AIM_TOLERANCE_DEG` of the target. Idle or turning towers can't bank shots.
- **Projectiles** home in on their target. If the target dies or escapes first, they fly to its last known
  position and disappear without dealing damage, except splash shots, which still explode there. Damage is fixed when fired, so upgrades don't affect shots
  already in the air.
- **Drawing order**: map, ground effects (scorch, dust), ground enemies, towers, projectiles, then flying
  enemies with a shadow offset below them, so planes always pass over everything.
- **Update order** in `GameWorld.update`: spawn → move enemies → towers fire → projectiles hit → remove
  finished enemies/projectiles. Removing last means every system sees the same enemy list during a frame.
- **Gold** only changes inside `GameWorld` (`buildTower`, `upgradeTower`, `sellTower`, kill rewards, wave
  bonus). `Tower.upgrade()` is package-private, so the UI can't upgrade without paying.

## Game events (observer pattern)

`GameWorld` announces what happens through `world.GameEvents` (`shotFired`, `projectileHit`, `enemyPushedBack`, `enemyKilled`,
`enemyEscaped`, `towerBuilt/Upgraded/Sold`, `waveStarted/Cleared`, `gameWon/Lost`). `GameScreen` listens
(inner class `ScreenEvents`) to play sounds, spawn effects, show floating text, record progress and open the
result panel. Tests listen with a recorder (`GameEventsTest`). The rules never reference audio or visuals.

## Input

Input is event-driven. `BaseScreen.show()` installs an `InputMultiplexer(stage, screenInput())`:
every click and key goes to the **Scene2D stage first** (buttons, panels); only what the UI did not handle
reaches the screen's own `InputAdapter` (map clicks, keyboard shortcuts).
Panels call `UiSkin.blockClicksThrough(panel)` so that clicks on their background are "handled" and never
fall through to the map.

## UI (Scene2D)

- `ui.UiSkin` is the style sheet, built in code, in the meadow palette: FreeType fonts (rendered at 2× and
  drawn at half size, so they stay sharp when the window is larger); rounded 9-patch backgrounds drawn at 4×
  with mipmaps (deep navy panels; coral "toy" buttons with a darker lip, pushed in when pressed; slate small
  buttons; teal for checked); a gold slider knob; code-drawn star, coin, heart and arrow icons (the font has
  no arrow glyphs). Screens only refer to style names.
- The title screen and level select draw a living meadow behind the UI (`screens.MenuBackdrop`: a real map,
  towers turning to follow aliens marching along its roads, UFOs with shadows, clouds, under a navy veil).
  Level cards show a picture of their map (`previews/<map>` in the atlas, made by `gradlew mapPreviews`).
- `Hud` (top bar), `ShopPanel` (tower shop, right side), `TowerPanel` (selected tower), `GameOverPanel`
  (result), `PausePanel`, `SettingsPanel` are Tables (ShopPanel is a Group, so its tab can stick out to the left). They never touch the world: buttons call back into the screen (lambdas/method references).
- Labels are only updated when their value changes (`setText` re-lays out text; doing it every frame for
  an unchanged value creates garbage).
- The shop slides with a Scene2D `moveTo` action. It keeps "open as the player wants" (saved in Settings) apart
  from "open right now": while a tower is being placed it slides away so the whole map is free, then comes
  back. `TowerIcon` draws a tower's base and head like the game does; `TowerText` builds the stats text used
  by both the shop info box and the tower panel. (No floating tooltips: libGDX tooltips always grow and shrink
  when shown and hidden, which flickered as the mouse crossed the cards.)
- Settings is an overlay panel, not a screen, because it opens from inside a running game and
  `changeScreen` disposes the screen being left.

## Rendering and the texture atlas

All sprites are packed into one texture (`assets/atlas/sprites.png` + `.atlas`) by the Gradle task
`packTextures` (root `build.gradle`), which runs automatically before anything that reads `assets/`.
One texture lets the `SpriteBatch` draw every sprite without switching textures, i.e. in very few draw calls.
Measured with the F3 overlay before the atlas: 16 draw calls with an empty map (mostly UI), 35 mid-wave;
the sprite share of that is what the atlas removes. (The UI could get the same treatment by packing the skin's
fonts and backgrounds into one texture with `PixmapPacker`.)
Packing keeps each image's full 64×64 frame (no whitespace stripping) so measured pivots stay valid, and
duplicates edge pixels into the padding to avoid seams on rotated sprites.

**Sharp on big screens.** The game world is 1280 x 720 units, stretched to the window (`FitViewport`): on a
maximised 1080p or 1440p screen every image is shown 1.5-2x bigger than its design size. So all art has
**twice the pixels it is drawn with** (`"resolution": 2` in render.json, `drawEffects ... 2`): the manifest
gives sizes in game units plus `texelsPerUnit`, `Sprite` draws each image at its game size, and effects use
`Sprites.FLAT_TEXELS_PER_UNIT`. The atlas (one 4096 page) and the tileset get **mipmaps** (pre-shrunk copies,
`MipMapLinearLinear`), so the same images also stay clean in a small window. Fonts were already rendered at
2x (`UiSkin.SUPERSAMPLE`).

The Tiled map uses its own tileset texture (`assets/tiles/meadow.png`, generated from the 3D kit's ground
tiles, 128 px per tile with 4 px of copied edge around each so scaled tiles never show seams). `GameScreen`
draws the ground itself, each tile into its 64 x 64 cell (libGDX's map renderer would draw tiles at their
pixel size). Over the finished world, `effects.CloudShadows` drifts a few big, faint cloud shadows with the wind (seeded per
level), and `GameScreen.drawMapFrame` darkens the map's edges a little and draws a navy line under the HUD.
Only the ground layer is drawn as tiles:
decorations name a 3D sprite (`Level.getDecor()`), which `GameScreen` draws standing up, in the same
back-to-front order as towers and enemies (a tree in front of a tower covers its foot, one behind it doesn't).

### 3D-rendered sprites (`tools` module, "meadow" style)

`gradlew renderSprites` turns free 3D models (OBJ) into the 2D sprites of the new look. Everything is set in
`assets-src/render.json`:
- **kits**: model folders. The Tower Defense Kit colours models from one swatch image (`colormap`), the
  Space Kit uses one flat colour per named material; a part names its model `"kit:model"` (`td` is default).
- **styles**: camera tilt (35° "3/4 view"), cel-shading bands, the palette (`swatches` for colormap kits,
  `materials` for material kits), crease/overlap lines, outline, drop shadow. `meadow` is the game's style.
- **palettes**: named colour accents per sprite: `alien` for every enemy (indigo hulls, violet glow, mint
  domes), one accent per tower (coral Gun, blue Cannon, icy Frost, ...).
- **stacks**: shared tower bodies (`round1..3`, `roundB1..3`, `square1..3`): the tower grows with each level.
- **sprites**: per sprite its parts (scale, turn, offset, centring), size, anchor (where the ground point
  under it lands), `rotations` (32 for turret heads, 16 for ground enemies; frames `name_00`, `name_01`, ...
  which the atlas groups into one list), `shadowOnly` (ground shadows for flyers), colour accents.

Output: PNGs in `assets-raw/sprites/r3d/` (packed with the rest; region names `r3d/<name>`, one 4096 atlas
page thanks to `combineSubdirectories`) and `assets/data/sprites3d.json`, the manifest the game reads: per
sprite its size, origin (the ground point under it, in pixels from the bottom-left), frame count and `top`
(how far above the origin the top of a tower body appears: where its head goes). Heads are rendered on
their own, small, and drawn at `body top`, so the atlas needs one head set per tower, not one per level.

In the game (`art` package): `SpriteManifest` reads the manifest, `Sprites` finds the `Sprite` for a data
name (3D if the manifest has it, else a plain atlas image), and a `Sprite` draws itself at a map position
facing an angle: tilted 3D sprites pick the closest pre-rendered frame (never rotated, so the light and the
3/4 view stay right), flat ones (projectiles, old 2D art) are rotated. `GameScreen` draws towers and ground
enemies **back to front** (by map y) so nearer, taller things overlap what stands behind them; shots then
fly from the muzzle (each head's measured barrel end, turned with the head) to the target's middle; aircraft come last, lifted `FLY_HEIGHT` above their
ground shadow. All game rules still work on the flat map positions: only the drawing is 3/4.

Everything else the game draws itself takes its colours from `art.Palette` (the meadow colours: navy
outline, cream, coral, gold, green, violet), and the effect images are drawn in code in the same toon style
(`tools.effects.EffectsGenerator`, `gradlew drawEffects`).

It is a small software renderer (`Rasterizer`: orthographic camera, depth buffer, flat normals;
`Finisher`: lines, outline, supersampling, shadow), so it needs no GPU or Blender and gives the same pixels
everywhere. The kits themselves are not in git (download them again, see CREDITS.md); the rendered PNGs are.

## Resource ownership (GPU memory)

Textures, fonts, batches, sounds and maps hold native/GPU memory that the garbage collector does not free;
each has exactly one owner that calls `dispose()`:

| Owner | Resources |
|---|---|
| `TowerDefenseGame` | `SpriteBatch`, `ShapeRenderer`, `UiSkin` (fonts + UI textures), `SoundBank`, the sprite `TextureAtlas` (shared by the battle, the menu backdrop and the level previews) |
| each screen (`BaseScreen`) | its `Stage` (which does not own the shared batch) |
| `GameScreen` | `Level` (map + tileset texture) |
| `MainMenuScreen`, `LevelSelectScreen` | their `MenuBackdrop` (a `Level`) |

`TowerDefenseGame.changeScreen(next)` switches screens and disposes the old one after the current frame
(`postRunnable`), because it is usually called from inside the old screen.

## Data loading and validation

`data.ContentLoader` reads JSON with libGDX's `JsonReader` and maps it to records by hand: Java records have
no no-argument constructors for automatic mappers, and hand mapping gives precise errors such as
`towers.json: tower 'gun', level 2: 'damage' must be >= 0 (was -3)`. Data is validated once, at the boundary;
record constructors re-check basic invariants as a safety net. The `parse...` methods take strings, so tests
need no files. `ShippedDataTest` loads the real files and checks every referenced sprite, sound and map exists,
and that every path a wave names is a polyline in its map (it reads the `.tmx` as plain XML).

## Saves

`save.Progress` (unlocks, stars, best result) and `save.Settings` are plain rules on top of a
`save.KeyValueStore` interface. The game uses `PreferencesStore` (libGDX `Preferences`); tests use a map.
Level progress is keyed by the level `id` in `levels.json`, so never rename an id once players have saves.
`Progress` can be created with `unlockAll` (driven by `TowerDefenseGame.UNLOCK_ALL_LEVELS`, a development switch)
so every level is playable while levels are being built; stars are still recorded normally.

The level select splits the level list into pages of 6 with `ui.Pages` (plain arithmetic, unit tested) and
rebuilds the card table on page change. A level's `hpMultiplier` is applied once while loading: `ContentLoader`
replaces each enemy type with a scaled copy (`EnemyType.withHpMultiplier`), so the game logic never knows about it.

## Testing

`gradlew core:test` runs JUnit 5 from the `assets/` folder. Coverage is concentrated where bugs hurt most:
movement and timing (`EnemyTest`, `WaveSpawnerTest`), combat (`TowerTest`, `ProjectileTest`), rules and
economy (`GameWorldTest`, `EconomyTest`, `GameEventsTest`), special mechanics: armor, slow, knockback,
splash, air/ground, several paths (`MechanicsTest`), data (`ContentLoaderTest`, `ShippedDataTest`)
and saves (`ProgressTest`). Tests define their own tower/enemy types (`TestTypes`), so balancing the JSON never
breaks them. Rendering and UI are verified by playing.
