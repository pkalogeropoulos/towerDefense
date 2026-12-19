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
    "targets": ["ground", "air"],
    "barrelLength": 37,
    "fireSound": "sounds/gun_shot.ogg",
    "sprites": { "base": "gun_body", "head": "gun_head", "projectile": "proj_bullet" },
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
| `description` | one line for the shop info box (bottom of the shop panel), e.g. what the tower is good at (optional, but every shipped tower needs one: a test checks it) | non-empty text |
| `projectileSpeed` | tiles/s | > 0 |
| `turnSpeed` | turret rotation, degrees/s | > 0 |
| `targets` | what it can shoot: `["ground"]`, `["air"]` or both (optional, default `["ground"]`) | only `"ground"` / `"air"` |
| `headPivotY` | only for old flat 2D heads (unused by the 3D sprites; removed in the clean-up step) | ≥ 0 |
| `barrelLength` | only for heads without a measured muzzle (old 2D heads); rendered heads know where their barrel ends (optional, default 30) | ≥ 0 |
| `fireSound` | sound file inside `assets/` | must exist |
| `sprites.base/head/projectile` | sprite names (see Sprites): `base` is the body, rendered once per level as `<base>_1`, `<base>_2`, ... | must exist |
| `levels[]` | level 1 = build, each next entry = an upgrade | at least one |
| `levels[].cost` | gold to build (level 1) or to upgrade to this level | whole number ≥ 0 |
| `levels[].range` | tiles from the tower centre | > 0 |
| `levels[].fireRate` | shots per second | > 0 |
| `levels[].damage` | HP per hit, before the enemy's armor | ≥ 0 |
| `levels[].splashRadius` | tiles: the shot explodes and damages every enemy it can target within this radius (optional) | ≥ 0 |
| `levels[].slow` | `{ "factor": 0.5, "seconds": 2 }`: speed × factor for that long (optional) | factor 0–1, seconds > 0 |
| `levels[].knockback` | tiles the hit pushes the enemy back along its path (optional) | ≥ 0 |
| `levels[].chain` | `{ "count": 3, "jump": 1.5 }`: chain lightning, `count` enemies hit in total (target included), each next one within `jump` tiles of the previous (optional) | count ≥ 2, jump > 0; not with `splashRadius` |
| `levels[].snare` | seconds the hit pins the enemy in place (optional) | ≥ 0 |

The optional effects combine freely (a slowing rocket is just data). Their rules:

- **Splash** always explodes, even if the target died on the way, and never hurts enemies the tower can't
  target (a ground-only splash ignores planes).
- **Slows don't stack**: the strongest active slow wins; an equal one only refreshes the duration.
- **Chain** hits the target, then jumps to the *nearest* enemy not hit yet (so it runs down a column of
  enemies), up to `count`. Every enemy takes the full damage minus its own armor. It only jumps to enemies
  the tower can target, and stops early when nobody is within `jump`.
- **Snares don't stack**: a new net only extends the timer to the longer one. When a snare ends, the enemy
  ignores nets for `Enemy.SNARE_IMMUNITY_SECONDS` (1 s, "breaking free"). A snared enemy can still be slowed
  and pushed back. Enemies with `snareImmune` are never netted.
- **Knockback** is a quick slide, not a jump (about 0.25 s, tuned by `Enemy.PUSH_EASE`), with skid dust;
  the enemy doesn't walk forward meanwhile, and is never pushed before the path start. After a push, an enemy ignores further pushes for
  `Enemy.KNOCKBACK_IMMUNITY_SECONDS` (2 s), so Fear Towers can't hold a wave forever. Enemies with
  `knockbackImmune` are never pushed.

Order matters: the shop shows towers in file order and key `1` is the first tower.
Selling refunds 70% of everything spent on the tower (`Tower.SELL_REFUND_PERCENT`).
Towers are drawn as a body for their current level (the tower grows with each upgrade) with the head on
its top: the body's `top` in the sprite manifest says where. Heads turn by picking the closest of their 32
pre-rendered angles. Shots, muzzle flashes and Tesla bolts start at the end of the barrel: `renderSprites`
measures it on each head (`"muzzle": true` in render.json; `{"minY": n}` skips a base plate wider than the
barrel, `[x, y]` sets it by hand for heads without one, like the Tesla's crystals).

## Enemies: `assets/data/enemies.json`

```json
{ "enemies": [
  { "id": "tank", "maxHp": 40, "speed": 0.8, "livesCost": 3, "reward": 25,
    "sprites": ["tank"] },
  { "id": "bomber", "maxHp": 25, "speed": 2, "livesCost": 2, "reward": 15, "flying": true,
    "sprites": ["bomber"] }
] }
```

| Field | Meaning | Rule |
|---|---|---|
| `id` | key used by waves | unique |
| `maxHp` | hit points | whole number ≥ 1 |
| `speed` | tiles/s | > 0 |
| `livesCost` | lives lost when it escapes | whole number ≥ 0 |
| `reward` | gold for a kill | whole number ≥ 0 |
| `sprites` | sprite names drawn bottom to top, all facing the walking direction (see Sprites) | at least one |
| `armor` | subtracted from every hit; a hit still does at least 1 damage (optional, default 0) | whole number ≥ 0 |
| `flying` | only towers with `"air"` in `targets` can shoot it; drawn above everything, lifted above its ground shadow (`<sprite>_shadow`) (optional) | true/false |
| `knockbackImmune` | ignores knockback, for bosses (optional) | true/false |
| `snareImmune` | ignores Snare nets, for bosses (optional) | true/false |
| `trail` | atlas region dropped behind it while it moves, e.g. dust, or a contrail for aircraft (drawn above towers) (optional) | must exist in the atlas |

Enemies turn by picking the closest of their 16 pre-rendered angles (a single-image sprite, like a round UFO,
never turns). Armor makes many weak hits useless: an armor-4 Heavy Tank takes 1 damage
from a 2-damage Gun bullet but 24 from a 28-damage Cannon shell. That is what gives each tower a job.

## Levels

### Level list: `assets/data/levels.json`

```json
{ "levels": [ { "id": "level1", "name": "First Steps", "file": "data/levels/level1.json" } ] }
```

Levels unlock in this order, and the level select shows them in pages ("worlds") of 6. The `id` is the save key for stars: **don't rename an id** once players have saves.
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
| `hpMultiplier` | multiplies the HP of every enemy in this level (optional, default 1); rewards stay the same | ≥ 0.1 |
| `waves[].groups[]` | released one group after another | at least one per wave |
| `enemy` | an enemy `id` | must exist (the error lists the known ids) |
| `count` | how many | ≥ 1 |
| `interval` | seconds between two enemies of the group | ≥ 0 |
| `delay` | seconds before the group's first enemy (optional, default 0) | ≥ 0 |
| `path` | name of the map path the group walks (optional, default: the map's first path) | must exist in the map |

Stars: ★★★ for ≥ 90% of the starting lives left, ★★ for ≥ 50%, ★ for any win (`save.Progress`).

**Balancing tip:** more or tougher enemies also means more gold (rewards), which funds more towers. To make a
level harder for good players, adjust the economy (starting gold, rewards, wave bonus, prices), not only
enemy counts.

## Maps (Tiled)

Open `assets/maps/*.tmx` in [Tiled](https://www.mapeditor.org/). Required layout (checked when loading):

| Layer | Type | Content |
|---|---|---|
| `ground` | tile layer, 20×10, 64×64 tiles | ground from the `meadow` tileset: plain ground or road |
| `decor` | tile layer (optional) | trees, rocks, crystals: any tile here **blocks building** |
| `path` | object layer | one or more **named polylines**: the enemy routes, in walking order |

- **Several paths:** give each polyline a name in Tiled (e.g. `west`, `north`, `air`) and pick one per wave
  group with `"path"`. A wrong name is reported when the level starts, and `ShippedDataTest` catches it at
  build time. Groups without `"path"` use the first polyline.
- **Air lanes:** a path is just a route; nothing forces it onto the road. For flying enemies, draw a polyline
  straight across the grass (Sky Lane's `air`), name it starting with `air`, and don't paint road under it.
- The path's first and last points may lie one tile outside the map, so enemies walk in from and out of the
  screen edge. Put points on tile centres.

**The meadow tileset** (`assets/tiles/meadow.tsx` + `.png`) is generated by `gradlew renderSprites` from the 3D
kit's ground tiles, seen straight down (the `tileset` section of `assets-src/render.json`). Don't edit it by
hand. Every tile has Tiled properties, visible in Tiled's tile properties panel:

| Property | Meaning |
|---|---|
| `kind` | `plain` (empty ground, **buildable**), `road` or `decor` |
| `theme` | `grass` or `sand` (desert maps): every ground tile exists in both |
| `roads` | for road pieces, the edges the road leaves through: `NS` = straight north-south, `ES` = a corner, `NESW` = a crossing, `N` = a dead end |
| `sprite` | for decorations: the 3D sprite the game draws there, standing up (the tile picture is only for Tiled) |
| `variant` | for plain ground with small details (flowers, tufts, clover, pebbles; in the desert pebbles, dry tufts, cacti, cracks): still plain, buildable ground, only livelier |

To draw a road in Tiled, pick for each road tile the piece whose `roads` matches its neighbours. Roads are one
tile wide and pieces join seamlessly; parallel roads may touch. The 17 shipped maps were converted from the old
2D tileset by `gradlew tools:convertMaps` (`tools.maps.MapConverter`), which rebuilds every road from the
ground paths; it skips maps that already use the meadow tileset.

**Level previews:** each level card shows its map. After changing a map, run `gradlew tools:mapPreviews
packTextures` (`tools.maps.MapPreviews` draws `assets-raw/sprites/previews/<map>.png`); `ShippedDataTest`
fails if a level's map has no preview.

**Ground variety:** `gradlew tools:decorateMaps` (`tools.maps.MapDecorator`) sprinkles the ground variants over
about a third of every map's plain ground, never the same variant next to itself. It is seeded by the map's
file name (the same map always looks the same) and resets variants first, so run it again after editing a map
in Tiled. It never touches roads or decorations, and variants are buildable: where you can build never
changes. Variants are added at the end of the tileset (`variants` in render.json), so tile ids stay stable;
to change one, replace it in the list rather than removing it.

Road entrances and exits get subtle chevron marks automatically (`world.RoadMarks`): a path is marked when a
ground (non-flying) group walks it, so flight lanes stay unmarked and aircraft can still surprise the player.
Strength and size: the `MARK_*` constants in `GameScreen`.

To add a level: create the map, create `data/levels/<name>.json`, add it to `levels.json`, run the tests.

### How the levels get harder

| Levels | Waves | Roads | Enemy HP | Notes |
|---|---|---|---|---|
| 1–6 | 3–6 | 1–2, one flight lane | ×1 | introduces every enemy type |
| 7 Switchback, 8 Oasis | 7 | 1 | ×1–1.1 | first Heavy Tanks as a final wave |
| 9 Pincer, 10 Short Fuse | 7–8 | 2 / short road | ×1.1–1.15 | Short Fuse ends with 3 Heavy Tanks |
| 11 Labyrinth, 12 Three Gates | 8 | 1 tight / 3 entrances | ×1.15–1.2 | cramped space, split defence |
| 13 Dust Storm, 14 Gauntlet | 9 | 1 + two flight lanes / straight | ×1.2–1.25 | air pressure / few build spots |
| 15 Crossfire, 16 Last Stand | 9–10 | 2 crossing + flight lane / 3 + flight lane | ×1.3–1.35 | several Heavy Tanks at once; Jets and Sky Fortresses join |
| 17 Air Raid | 10 | short road + 3 flight lanes | ×1.35 | mostly aircraft: Flak (and Guns for Jets) are the answer |

Jets first appear in 13 Dust Storm, Sky Fortresses in its final wave.

Starting gold rises with the levels, but more slowly than the threat. Balance was checked with a headless bot:
the lowest share of its starting gold at which a fixed-strategy bot still wins goes from about 70% (level 7)
to 85–100% (levels 12–17). On levels with aircraft the bot gives anti-air towers the same share of its
builds as the level's share of flying enemy HP (at least half); Air Raid is measured with Flak as its anti-air.

## Sprites

Towers, enemies and most projectiles are **3D-rendered** in the game's "meadow" style (alien invasion):

1. Add or change the sprite in `assets-src/render.json` (parts from the 3D kits, palette, angles; see
   docs/ARCHITECTURE.md, "3D-rendered sprites").
2. Run `gradlew renderSprites packTextures`: PNGs go to `assets-raw/sprites/r3d/`, their sizes, origins,
   frame counts and heights to `assets/data/sprites3d.json`.
   Images get twice the pixels they are drawn with (`"resolution": 2`); sizes in render.json stay in game
   units (a tile = 64).
3. Use the sprite's name in JSON. A name that is in `sprites3d.json` is a 3D sprite; any other name is a plain
   2D atlas image (the effects and a few projectiles).
4. Commit the PNGs, the manifest and the regenerated `assets/atlas/` files.

| Data | Sprite |
|---|---|
| Gun, Cannon, Rocket, Frost, Fear, Tesla, Snare, Flak | `<id>_body` (3 levels) + `<id>_head` (32 angles) |
| Soldier, Scout, Moto, Armored, Tank, Heavy Tank | alien trooper, rover, hover racer, speeder, mining craft, cargo hauler (16 angles) |
| Bomber, Jet, Sky Fortress | UFOs of 3 sizes (+ `_shadow`); the Fortress is armed and has 16 angles |
| projectiles | `proj_bullet` (Gun), `proj_cannonball` (Cannon), `proj_rocket` (Rocket), `proj_frost` (Frost), `proj_arrow` (Flak); Fear and Tesla orbs and the Snare net are drawn effects (below) |

**Effects** (`fx_*`: flash, sparks, scorch, explosion, ring, dust, contrail) and the Fear/Tesla orbs and Snare
net are drawn in code in the same toon style (flat colour bands, navy outline): `gradlew drawEffects`
(`tools.effects.EffectsGenerator`) writes them into `assets-raw/sprites`; then `gradlew packTextures`. Keep
their key points when changing them: the flash's base 14 px above the bottom, the explosion's ~30 px radius.

Feedback that is code, not images (constants in `GameScreen`): a hit enemy flashes white (`HIT_FLASH_*`),
an enemy slowed by Frost gets a frosty white glaze while the slow lasts (`FROST_GLAZE*`),
Rocket blasts and boss deaths shake the screen (`SHAKE_*`). Range circles, the selection ring, the
"can't build" tile, health bars, road marks and Tesla lightning use the meadow colours of `art.Palette`.

Plain 2D images:

1. Put a PNG in `assets-raw/sprites/`. The file name without `.png` becomes its region name.
2. Run `gradlew packTextures` (also runs automatically before `lwjgl3:run` and `core:test`).
3. Refer to the region name in JSON.
4. Commit the regenerated `assets/atlas/` files, so the game also runs when started without Gradle.

Kenney's individual PNGs are numbered one lower than their tilesheet ids: file `towerDefense_tile245.png`
is sheet tile 246.

## Sounds

- Tower shots: `fireSound` in `towers.json`.
- On hit: shots with `splashRadius` play `ROCKET_EXPLOSION` (plus a fireball sized to the radius), all others
  `HIT`, except chain shots (`ZAP`, plus the lightning bolt), snare shots (`NET_HIT`) and shots from air-only
  towers (`AIR_BURST`, plus a small burst in the sky, no scorch mark); a knockback that
  actually moved the enemy plays `PUSH`.
- Everything else: the `Sfx` enum in `audio/SoundBank.java` (file and volume per sound). To swap a sound,
  replace the file in `assets/sounds/` or change the enum.
- Use short `.ogg` files. The same sound never starts twice within 60 ms and gets ±8% pitch variation,
  so many towers firing stays pleasant.
