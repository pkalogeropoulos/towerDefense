# Credits

## Code

- [libGDX](https://libgdx.com/) (Apache License 2.0), including gdx-freetype and gdx-tools (TexturePacker)
- [LWJGL 3](https://www.lwjgl.org/) (BSD 3-Clause), desktop backend
- Project generated with [gdx-liftoff](https://github.com/libgdx/gdx-liftoff); desktop packaging via the
  Construo Gradle plugin (`io.github.fourlastor.construo`)

## Assets

All third-party assets are by **Kenney** ([kenney.nl](https://kenney.nl)) under
**Creative Commons Zero (CC0 1.0)**: free for personal and commercial use, credit appreciated but not required.

| Pack | Used for | Source |
|---|---|---|
| Kenney Fonts | UI font *Kenney Future* | https://kenney.nl/assets/kenney-fonts |
| Sci-Fi Sounds | shots, hits, explosions | https://kenney.nl/assets/sci-fi-sounds |
| Interface Sounds | clicks, build, upgrade, sell, errors | https://kenney.nl/assets/interface-sounds |
| Music Jingles | victory and defeat jingles | https://kenney.nl/assets/music-jingles |
| Tower Defense Kit (3D, v2.1) | map tiles, trees, rocks, crystals, towers, turret heads, UFOs, projectiles (rendered by `gradlew renderSprites`, recoloured and re-shaded by our renderer) | https://kenney.nl/assets/tower-defense-kit |
| Space Kit (3D, v2.0) | alien ground units, the Rocket/Frost/Fear turret heads (rendered the same way) | https://kenney.nl/assets/space-kit |

The license files ship inside the downloaded packs (`raw/<pack>/License.txt`, `assets-src/<kit>/License.txt`); the Kenney Fonts download
contains no license file, its CC0 license is stated on the pack's page above.

Modifications:
- Every sprite and map tile is rendered from the two 3D kits by our own renderer (`tools.sprites`), with our
  palette, cel shading, outlines and shadows; the map tileset and its ground variants are built the same way.
- All effect images (`fx_*`), the Fear and Tesla orbs, the Snare net and the ground details (flowers, tufts,
  pebbles...) are drawn in code (`tools.effects`).
- Until the redesign the game used Kenney's 2D "Tower Defense (top-down)" pack; nothing from it remains.
