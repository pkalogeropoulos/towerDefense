# Content guide

Everything gameplay-related is data. Edit a file, press **F5** in a running game (reloads all JSON and restarts
the level), play. Invalid data is reported on screen with the file and position, and the game keeps running.
`gradlew core:test` also validates every shipped file (`ShippedDataTest`).

**Units in the JSON:** distances in **tiles** (1 tile = 64 world units), speeds in **tiles per second**,
times in **seconds**, turn speed in **degrees per second**. The loader converts to world units.

## Towers: `assets/data/towers.json`

```json
{ "towers": [ {
    "id": "gun", "name": "Gun",
    "projectileSpeed": 8, "turnSpeed": 540,
    "fireSound": "sounds/gun_shot.ogg",
    "sprites": { "base": "tower_base_gun", "head": "tower_head_gun", "projectile": "bullet_gun" },
    "levels": [
      { "cost": 50, "range": 2.5,  "fireRate": 3,   "damage": 2 },
      { "cost": 40, "range": 2.75, "fireRate": 3.5, "damage": 3 }
    ]
} ] }
```

| Field | Meaning | Rule |
|---|---|---|
| `id` | unique key | non-empty, unique |
| `name` | shown in the shop and tower panel | non-empty |
| `projectileSpeed` | tiles/s | > 0 |
| `turnSpeed` | turret rotation, degrees/s | > 0 |
| `fireSound` | sound file inside `assets/` | must exist |
| `sprites.base/head/projectile` | atlas region names (see Sprites) | must exist in the atlas |
| `levels[]` | level 1 = build, each next entry = an upgrade | at least one |
| `levels[].cost` | gold to build (level 1) or to upgrade to this level | whole number ≥ 0 |
| `levels[].range` | tiles from the tower centre | > 0 |
| `levels[].fireRate` | shots per second | > 0 |
| `levels[].damage` | HP per hit | ≥ 0 |

Order matters: the shop shows towers in file order and key `1` is the first tower.
Selling refunds 70% of everything spent on the tower (`Tower.SELL_REFUND_PERCENT`).
Turret head sprites must point **up** and have their round body centre 22 px above the bottom of the 64×64
image (`GameScreen.HEAD_PIVOT_Y`), like the Kenney heads.

## Enemies: `assets/data/enemies.json`

```json
{ "enemies": [
  { "id": "tank", "maxHp": 40, "speed": 0.8, "livesCost": 3, "reward": 25,
    "sprites": ["tank_body", "tank_turret"] }
] }
```

| Field | Meaning | Rule |
|---|---|---|
| `id` | key used by waves | unique |
| `maxHp` | hit points | whole number ≥ 1 |
| `speed` | tiles/s | > 0 |
| `livesCost` | lives lost when it escapes | whole number ≥ 0 |
| `reward` | gold for a kill | whole number ≥ 0 |
| `sprites` | atlas regions drawn bottom to top, all rotated to the walking direction | at least one |

Enemy sprites must face **right**.

## Levels

### Level list: `assets/data/levels.json`

```json
{ "levels": [ { "id": "level1", "name": "First Steps", "file": "data/levels/level1.json" } ] }
```

Levels unlock in this order. The `id` is the save key for stars: **don't rename an id** once players have saves.
Every file in `data/levels/` must be listed here (a test checks it).

### One level: `assets/data/levels/<name>.json`

```json
{
  "map": "maps/level1.tmx",
  "startingGold": 150, "startingLives": 20, "waveClearBonus": 30,
  "waves": [
    { "groups": [
        { "enemy": "soldier", "count": 10, "interval": 0.7 },
        { "enemy": "scout",   "count": 4,  "interval": 0.5, "delay": 1.5 }
    ] }
  ]
}
```

| Field | Meaning | Rule |
|---|---|---|
| `map` | Tiled map inside `assets/` | must exist |
| `startingGold` / `startingLives` | at the start | gold ≥ 0, lives ≥ 1 |
| `waveClearBonus` | gold paid when a wave is cleared | ≥ 0 |
| `waves[].groups[]` | released one group after another | at least one per wave |
| `enemy` | an enemy `id` | must exist (the error lists the known ids) |
| `count` | how many | ≥ 1 |
| `interval` | seconds between two enemies of the group | ≥ 0 |
| `delay` | seconds before the group's first enemy (optional, default 0) | ≥ 0 |

Stars: ★★★ for ≥ 90% of the starting lives left, ★★ for ≥ 50%, ★ for any win (`save.Progress`).

**Balancing tip:** more or tougher enemies also means more gold (rewards), which funds more towers. To make a
level harder for good players, adjust the economy (starting gold, rewards, wave bonus, prices), not only
enemy counts.

## Maps (Tiled)

Open `assets/maps/*.tmx` in [Tiled](https://www.mapeditor.org/). Required layout (checked when loading):

| Layer | Type | Content |
|---|---|---|
| `ground` | tile layer, 20×10, 64×64 tiles | terrain from the `terrain` tileset |
| `decor` | tile layer (optional) | bushes, rocks: any tile here **blocks building** |
| `path` | object layer | exactly **one polyline**: the enemy route, in walking order |

- Build permission comes from the tileset: tiles with the custom property `buildable = true` in
  `assets/tiles/terrain.tsx` accept towers. Set it once per tile type; every map inherits it.
- The path's first and last points may lie one tile outside the map, so enemies walk in from and out of the
  screen edge. Put points on tile centres.
- Roads look right with these tiles. Numbers are global tile ids; **Tiled shows the id minus 1**.

| Tile | Use |
|---|---|
| 94 | road (full dirt) |
| 120 | plain grass |
| 93 / 95 | grass with the road to its right / left |
| 71 / 117 | grass with the road below / above it |
| 70 / 72 / 116 / 118 | outer corners: road diagonally bottom-right / bottom-left / top-right / top-left |
| 300 / 301 / 302 / 303 | inner corners: road above+left / above+right / below+left / below+right |
| 131–135, 136–138 | decorations: bushes, rocks (put them in the `decor` layer) |

  Tiles 300–303 are custom: merged edge tiles added as an extra row below the Kenney sheet in `terrain.png`.
  Leave at least two grass tiles between parallel road segments; there is no tile with road on both sides.

To add a level: create the map, create `data/levels/<name>.json`, add it to `levels.json`, run the tests.

## Sprites

1. Put a PNG in `assets-raw/sprites/`. The file name without `.png` becomes its region name.
2. Run `gradlew packTextures` (also runs automatically before `lwjgl3:run` and `core:test`).
3. Refer to the region name in JSON.
4. Commit the regenerated `assets/atlas/` files, so the game also runs when started without Gradle.

Kenney's individual PNGs are numbered one lower than their tilesheet ids: file `towerDefense_tile245.png`
is sheet tile 246.

## Sounds

- Tower shots: `fireSound` in `towers.json`.
- Everything else: the `Sfx` enum in `audio/SoundBank.java` (file and volume per sound). To swap a sound,
  replace the file in `assets/sounds/` or change the enum.
- Use short `.ogg` files. The same sound never starts twice within 60 ms and gets ±8% pitch variation,
  so many towers firing stays pleasant.
