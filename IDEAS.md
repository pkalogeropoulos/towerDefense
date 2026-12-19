# Ideas

Things to check or build later. Nothing here is promised: it's a parking lot so ideas don't get lost.
Tick or delete entries as they're done or dropped.

## Before release
- [ ] **Lock the levels again.** `TowerDefenseGame.UNLOCK_ALL_LEVELS` is `true` during development, so every
      level is playable. Set it to `false` (normal rule: win a level to unlock the next one).
- [ ] Steam packaging (roadmap step 9): jpackage/installer, Steamworks, store page, achievements.

### Going public: market check (Dec 2026)
- **Art:** our sprites are Kenney's free CC0 "Tower Defense (Top-Down)" pack. Many itch.io and game-jam tower
  defense games use it (e.g. *Vindicta*), so players recognise it at once. No successful Steam game is built on it.
- **Gameplay:** fixed roads, upgrades, air vs ground, armour, slows and stars are genre standards.
  - *Fieldrunners* 1/2: military towers, land and air enemies.
  - *Bloons TD 6*: shop panel, upgrades.
  - *Kingdom Rush*: road campaign, stars.
- **Market:** about 550 tower defense games released on Steam in 2025, more in 2026. The genre does slightly
  worse than the Steam average at reaching 1,000 reviews.
- **Recent small-team hits all have a twist:**
  - *Gnomes*: roguelike plus maze-building.
  - *Tangy TD*: tower synergies and builds.
  - *Towerful Defense*: roguelike runs.

  They also used a demo, Steam Next Fest and outreach to streamers.

**Plan:**
- [ ] **Step 1: free itch.io release** of the current game, to get feedback from strangers. Cheap, and honest
      about the free art.
- [ ] **Step 2: find a hook** before a paid Steam release, so the game is "a tower defense where X". Candidates:
  - roguelike runs with random tower or perk picks
  - synergies between towers
  - endless mode with high scores
  - difficulty modes
- [ ] **Step 3: an own visual identity.**
  - Recolour or redraw at least the towers and enemies.
  - A title logo.
  - A theme per world, so it doesn't read as "the Kenney tower defense".
- [ ] **Step 4: Steam marketing.**
  - Steam page early, to collect wishlists.
  - A playable demo for Steam Next Fest or the Tower Defense Fest.
  - Personal emails to streamers and YouTubers who play tower defense.

## Redesign (meadow style, alien invasion)
- [x] 2a: every tower and enemy rendered from the 3D kits (`gradlew renderSprites`)
- [x] 2b: the game draws them (3/4 view, angle frames, growing towers, flying shadows)
- [x] 2c: maps in the new style (rendered road tiles, converter for all 17 maps, 3D decorations)
- [x] 2d-1: effects, projectiles and on-map markers in the toon style; hit flash, screen shake
- [x] 2d-2: livelier maps (ground variants, drifting cloud shadows, framed edges)
- [ ] 2d-3: HUD, shop, panels, menus in the meadow palette; title screen; map previews on level cards
- [ ] 2e: clean-up once nothing uses the old art: old 2D tower/enemy/bullet sprites, `headPivotY` and other
  flat-sprite code, the old tileset and its CREDITS notes
- [ ] Maps: more decor kinds (fences, crates, alien wreckage), real map borders (cliffs, forest edge), ambient
      animals or butterflies; a "cloud shadows" switch in the settings.
- [ ] Settings: a "screen shake" on/off switch (accessibility).


## Additional towers to consider
- lazer beam that shoots in a straight line only (with high damage)
- fire pit that burns everything in its radius
- flight scrambler that makes airplanes go to the ground

## Additional game mechanics/functionalities to consider
- phantom enemies, these enemies can come from every part of the map and do not respect the path. They all have to get from the same exit though
- maps that waves are non-stop and you have to hold for a number of minutes
- reverse maps. Start with many towers and upgrades and slowly subtract


## Roadmap to "top notch" (Dec 2026)
Suggested order: 1 -> 2 -> 3 (prototype on 2-3 maps) -> itch.io release for feedback -> 4 and 5 based on what players say.

### 1. Finish the look (redesign 2d + 2e)
- [ ] Effects in the new style: explosions, frost sparks, Tesla orb, Snare net, Rocket missile are still flat 2D.
      Render them from the kits or make soft particle effects in the meadow palette; hit flashes on enemies,
      a small screen shake on big explosions.
- [ ] Livelier maps: grass variation (flowers, darker patches, pebbles) and map borders (cliffs, fences,
      forest edges) so the field doesn't just end.
- [ ] UI in the meadow palette: HUD, shop, panels and menus; a title screen made from the 3D art.
- [ ] Clean-up (2e): remove the old 2D art and the flat-sprite code.

### 2. Game feel ("juice")
- [ ] Towers bounce when built or upgraded, heads recoil when firing, enemies squash on hit.
- [ ] Dust puffs under walking aliens, UFOs bob up and down.
- [ ] Popping gold and kill numbers, an animated "Wave 5" banner, slow motion when the last enemy dies.
- [ ] Sound: better shot and impact sounds, background music per world.

### 3. A hook ("a tower defense where X"), needed before a paid Steam release
- [ ] **Roguelite runs** (recommended): after each wave pick 1 of 3 upgrades ("Frost also slows aircraft",
      "Cannons split into 3"), so every run plays differently. Builds on our data-driven towers, little new art.
- [ ] Tower synergies: neighbouring towers boost each other (e.g. Tesla next to Frost: frozen enemies take
      double lightning damage).
- [ ] Alien tech: destroyed UFOs drop parts to spend on special tower upgrades between levels.

### 4. Depth and replay value
- [ ] Next-wave preview and targeting modes (first / strongest / fastest), see Gameplay below.
- [ ] New enemies as Space Kit models: healer, shielded, splitter.
- [ ] Endless mode with a high score per map; difficulty modes.
- [ ] A boss level at the end of each world: a giant mothership with phases.

### 5. Ready for players
- [ ] Tutorial level with short hints (building, upgrading, anti-air).
- [ ] Settings and accessibility: key rebinding, colour-blind-safe range circle, UI scaling.
- [ ] Free itch.io release (see "Going public" above) to playtest with strangers before Steam.

## Balance to verify by playtesting
- [ ] Levels 13–17 sit near the edge for the test bot (it needs 85–100% of the starting gold). A human who adapts
      (Frost/Snare at chokepoints, Cannons vs armored, Flak vs Sky Fortresses) should do better; check that
      none of them feels unfair, especially Dust Storm, Crossfire and Air Raid.
- [ ] Level 7 (Switchback) is gentler than levels 3–6 on purpose (a breather at the start of World 2). Keep it
      or make it harder?
- [ ] Flak makes Sky Lane much easier for the bot (needs 40% of the starting gold instead of 90%). Fine for an
      air-heavy level where Flak is "the answer", but if it feels too strong: lower its level-1 damage
      (30 → 25 still one-shots a plain Bomber) or raise its cost. Future air levels could add tougher flyers.
- [ ] Rockets (5 tiles/s) can't catch Jets (5 tiles/s): intended (Gun or Flak for Jets), but check that it
      reads as fair in play, not as a bug. Option: make rockets faster.
- [ ] Air Raid is meant to be won with Flak + Guns. Should a level ever *require* one tower? If not, give the
      Rocket a fair chance there (faster rockets, or fewer Jets).
- [ ] The bot uses one fixed build order, so its results swing ±5–10% with small gold changes. A smarter bot
      (adapts tower choice to the wave) would make the difficulty numbers more trustworthy.

## Making levels harder (beyond what levels 7–16 already use)
Levels 7–16 get harder with more waves, harder enemy mixes, more entrances, shorter roads, less build space,
tighter gold and the per-level `hpMultiplier`. Further levers to try:

- **New enemy types**
  - *Healer*: heals nearby enemies every few seconds (kill it first).
  - *Shielded*: a shield that absorbs the first N hits or damage points, then breaks.
  - *Splitter*: splits into 2–3 small, fast enemies when killed.
  - *Regenerating*: slowly regains HP while not being hit.
  - *Stealth / camo*: invisible to most towers unless a "detector" tower is nearby.
  - *Fast flyer*: a light, quick air unit that pressures anti-air coverage.
  - *Boss with phases*: speeds up or calls in escorts below 50% HP.
- **Per-level modifiers in the level JSON**, alongside `hpMultiplier`:
  - `speedMultiplier` (faster enemies)
  - `armorBonus` (+1 armor for everyone)
  - `rewardMultiplier` < 1 (less gold per kill)
- **Restrictions as level rules**
  - a tower limit ("max 8 towers")
  - banned towers ("no Frost on this map")
  - a single allowed tower type as a challenge level
- **Lives**: fewer starting lives on later levels (e.g. 10), or a "one life" challenge.
- **Difficulty modes** (Easy / Normal / Hard): multiply HP, gold and lives globally per mode. Stars could be per mode.
- **Endless mode**: waves keep coming and scale up; a high-score per map.
- **Map hazards**: tiles that become unbuildable mid-level, or a road that opens a second route in later waves.
- **Wave pacing**: shorter pauses between waves, or waves that start automatically after a countdown.

## Gameplay
- [ ] Next-wave preview (which enemies come next), with a gold bonus for calling a wave early.
- [ ] Targeting modes per tower: first / last / strongest / closest.
- [ ] Selling refunds less mid-wave than between waves (discourages sell-and-rebuild tricks).
- [ ] Tower special abilities with a cooldown (BTD-style), or a third upgrade path per tower.

## UI
- [ ] Move the selected tower's upgrade/sell panel into the right side panel (next BTD6-style step).
- [ ] Level select: a themed background per world, and a world name ("Grasslands", "Desert", ...).
- [ ] Show each level's difficulty (e.g. skulls 1–5) and wave count on its card.

## Tools and content pipeline
- [ ] Update the roster artifact (map catalog page) with levels 7–16.
- [ ] Make the "gold margin" balance check (lowest share of starting gold at which the strong bot still wins)
      a proper Gradle task instead of a scratch harness, so balance can be rechecked after every change.
