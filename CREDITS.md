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
| Tower Defense (top-down) | effects, a few projectiles (the old tiles, towers and enemies are no longer used; removed in the clean-up step) | https://kenney.nl/assets/tower-defense-top-down |
| Kenney Fonts | UI font *Kenney Future* | https://kenney.nl/assets/kenney-fonts |
| Sci-Fi Sounds | shots, hits, explosions | https://kenney.nl/assets/sci-fi-sounds |
| Interface Sounds | clicks, build, upgrade, sell, errors | https://kenney.nl/assets/interface-sounds |
| Music Jingles | victory and defeat jingles | https://kenney.nl/assets/music-jingles |
| Tower Defense Kit (3D, v2.1) | map tiles, trees, rocks, crystals, towers, turret heads, UFOs, projectiles (rendered by `gradlew renderSprites`, recoloured and re-shaded by our renderer) | https://kenney.nl/assets/tower-defense-kit |
| Space Kit (3D, v2.0) | alien ground units, the Rocket/Frost/Fear turret heads (rendered the same way) | https://kenney.nl/assets/space-kit |

The license files ship inside the downloaded packs (`raw/<pack>/License.txt`, `assets-src/<kit>/License.txt`); the Kenney Fonts download
contains no license file, its CC0 license is stated on the pack's page above.

Modifications:
- Eight road inner-corner tiles (ids 300–303 grass, 304–307 sand, in `assets/tiles/terrain.png`) were created by
  merging Kenney edge tiles; level maps were assembled from the tileset.
- The Frost, Fear and Moto sprites (and the frost spark `fx_frost`) are Kenney sprites recoloured; `fx_ring`, `fx_dust`, `fx_explosion`, the Tesla
  head and orb, the Snare net, the Flak head and missile, the Jet, the Sky Fortress and the contrail puff (`fx_contrail`) were drawn in code (the Flak base is a recoloured Kenney base); the Snare head is a recoloured Kenney head with that net on it.
