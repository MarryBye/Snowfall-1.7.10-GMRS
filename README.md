# Snowfall

Winter snow for Minecraft 1.7.10. Snow accumulates in layers, stacks upward when allowed, rests on leaves and under
tree canopies, and tints leaves, grass, flowers, ferns, vines, sugar cane and lily pads with a blended frost colour.
Flowers, tall grass, fences, fence gates, walls, glass panes, iron bars, doors, bottom slabs, straight stairs, flower
pots, signs, brewing stands, anvils and chests can hold diggable snow without replacing the original block. Sneak and
right-click with a shovel removes one layer and drops a snowball in survival. Snowlogging data is stored in each
chunk's NBT tag, is synchronized from the server to clients, and is migrated once from older worlds. The snow base in
visual mode is baked into the chunk mesh.

Absolute winter can be enabled for a configurable list of dimensions, with configurable snow biomes, excluded biomes,
water freezing, surface lava quenching, and an optional one-time retrofit of existing chunks. The server also
synchronizes its gameplay configuration to connecting clients and restores the local client configuration after
disconnecting.

Every screen can show falling snow, a growing snow bank and snow caps over buttons, panels, text fields, slots,
supported MBUI components, NEI widgets, the hotbar, the experience bar, Backhand's offhand slot and Xaero's Minimap.
All options are exposed in the MBUI configuration screen, including diagnostic logging which defaults to off.

## Requirements

Snowfall runs on Minecraft 1.7.10 with Forge 10.13.4.1614. Snowfall declares only the mandatory dependencies below and
no other mod dependencies.

| Dependency | Minimum version | Manual download |
| --- | --- | --- |
| Minecraft Forge | 10.13.4.1614 | [Forge 1.7.10 downloads](https://files.minecraftforge.net/net/minecraftforge/forge/index_1.7.10.html) |
| UniMixins | 0.3.2-all | [Modrinth](https://modrinth.com/mod/unimixins) |
| MBUI | 2.1.1 | [GitHub releases](https://github.com/MarryBye/MBUI-1.7.10-GMRS/releases) |

MBUI provides the in-game configuration screen. UniMixins provides Mixin. Neither can be skipped.

## Compatible mods

Optional integrations are detected at runtime and are not required to play:

- Not Enough Items
- Backhand
- Et Futurum Requiem
- Xaero's Minimap
- Biomes O' Plenty
- Oceans And Caves
- Tectonic Continents
- Hydrogenium

Snow caps follow supported widgets, the offhand hotbar slot and the minimap frame, and stay hidden while a HUD element
is hidden. Biomes O' Plenty leaves and plants receive the frost tint through a late mixin loaded only when that mod is
present on the client. The Angelica and Celeritas shader material hook is reflective and stays inactive when the
renderer is absent.

## Installation

### From a release

1. Download `Snowfall-<version>-1.7.10-GMRS.jar` from
   [Releases](https://github.com/MarryBye/Snowfall-1.7.10-GMRS/releases). Install only the plain release jar. The
   `-dev` and `-sources` jars are not playable and are not installed.
2. Put the jar in the `mods/` folder of the Minecraft instance.
3. Add MBUI and UniMixins from the table above to the same `mods/` folder.
4. Start Minecraft with Forge 1.7.10.

### From source

1. Install JDK 25. The build pins it in `.java-version` and `gradle/gradle-daemon-jvm.properties`.
2. Build the mod:

   ```bash
   ./gradlew build
   ```

3. The playable jar is written to `build/libs/` as `Snowfall-<version>-1.7.10-GMRS.jar`. Gradle resolves the
   dependencies from `dependencies.gradle`; assets are stored in the repository, so a fresh clone builds offline.
   Do not place dependency jars in `libs/`.
4. `./gradlew runClient` starts a development client with the required dependencies on the classpath. `runClient25`
   uses modern Java with lwjgl3ify and Hodgepodge when available.

## Snowlogging

Snowlogging keeps the original block in the world. Right-click a supported plant or block with a snow layer to add a
diggable visual layer. The layer depth lives in the chunk's NBT data through a compact in-memory sub-chunk map, not in
a tile entity. The block keeps its collision, fence connections, redstone, door logic, chest inventory and anvil GUI.
Sneak and right-click with a shovel to remove one layer and collect snowballs. Normal interactions with chests, doors
and anvils keep working. A single layer has no collision; from the second layer snow adds collision so the player can
step onto it. Open doors, open fence gates and rails never block passage. A fence or slab that Oceans And Caves has
waterlogged takes no snow. Saplings and mushrooms shed their snow when they grow.

Breaking a snowcovered block converts its snow into a real snow layer in the same tick. Any other block change, such
as an explosion, flowing water, fire, a piston or breaking the ground under a snowcovered plant, converts or drops the
snow immediately as well. A block placed where a real snow layer sits inherits that snow. Slabs use the lower half
surface geometry, straight stairs use the lower step surface, inverted stairs support real snow on their flat top,
and fully filled bottom slabs and straight stairs can receive a real snow layer above. Blocks can be added to or
removed from snowlogging with the whitelist and blacklist options.

The chunk storage is keyed by dimension and chunk and is dropped when a chunk unloads. Old worlds created before
chunk NBT storage are migrated once when their chunks load. The `Real Snowlogging` option switches between the
interactive snow map and automatic visual mode. In visual mode the decorative base is baked into the chunk mesh when
all four horizontal sides carry snow, so no per-frame world scan runs. The automatic base is disabled while real
snowlogging is enabled.

## Snow and trees

Snow builds up during snowfall, with separate control over layers per block and total stack height. Lower blocks in
a tall stack fill to a full block so the next block can start on top, while the top block is limited by its layer
setting. Full snow blocks count as ground, so snow also settles on snowy terrain and builds. No automatic snow appears
where the block light is 10 or higher. Snow on leaves is limited to one block so canopies do not grow towers. Optional snow smoothing prefers
growing lower neighbouring columns when one column is much taller. Snow under tree canopies reaches the ground even
when leaves, vines or moss are present, while wooden planks and roofs under a tree are treated as normal support
rather than tree trunks. Snow and ice melting continues near warm light sources even during snowfall.

Leaves and plants keep their vanilla textures and receive a blended frost tint that preserves base colour variation.
Leaves whose texture is already green, such as the firs of Biomes O' Plenty, get a frosted copy of that texture, which
is made while the game loads.
The tint applies in snowy biomes, under snow and on open columns in snowy weather, and stops under a solid roof so
indoor foliage stays green. Biomes O' Plenty colorized leaves, foliage, wisteria, tree moss and flower vine are
supported through a late client mixin with both development and SRG method names. Plant and leaf tint whitelists and
blacklists can include modded blocks by registry name and metadata.

## Absolute winter

Absolute winter makes every biome in the configured dimensions act as a snowy biome without changing the biome
identity. It is enabled before world creation for new chunks. Generation freezes surface water, quenches surface lava
when enabled, and places top snow and under-tree snow, also on lakes and tree crowns that reach into neighbouring
chunks. Water under roofs and in caves stays liquid. A chunk is marked as covered once no neighbour from before the
winter shares it; the retrofit covers the others.
The weather and rain renderer use the absolute winter rules, and vanilla snow and ice still work when Snowfall is
disabled or a biome is not snowy.

Dimensions, snow biomes and excluded biomes are configured by lists. The Nether and End are excluded by default,
while other modded dimensions with snowy biomes receive snow accumulation, snowlogging, frost tinting and water
freezing according to the same rules. The retrofit option is off by default; when enabled, existing chunks without
the chunk coverage flag are covered once after their neighbours are loaded. Freezing depth and surface lava quenching
have separate options.

## Weather

Snowfall is drawn in every biome where snow settles, including modded ones that are too warm for the vanilla renderer,
such as the Dead Forest of Biomes O' Plenty. This also works with the weather renderer of Angelica.

Bad weather in deserts is a sandstorm: grains of sand and dust fly with the wind, and sand coloured fog hides the
distance. No rain falls there, also in modded deserts that allow it otherwise. A desert is a biome with the Forge type
SANDY and HOT or DRY and a temperature of at least 1.0, so sandy steppes and beaches keep their rain. Under a roof no
sand flies. The storm only changes what you see, and absolute winter turns it into snowfall. The `desertSandstorm`
option turns it off, and the particle setting of the game thins it out.
Shader packs ignore the fog of the game, so with one active in Angelica the storm draws its own veil of dust.

## GUI snow

GUI snow has three screen parts: falling flakes, a bottom snow bank and element caps. The bank grows from the flakes
that land on it: gusts pile up hills, and a slope that gets too steep crumbles into small cubes that tumble down to both
sides. The bank scales with snow intensity, stops when intensity is zero, and restarts when a screen is reopened.
Element caps are drawn over container panels, buttons, framed text fields, visible container slots, supported MBUI
components, NEI widgets, the hotbar, the experience bar, Backhand's slot and Xaero's Minimap. A separate HUD toggle
controls the hotbar, experience bar and HUD overlays. Screens in the configurable blacklist receive no GUI snow.
Tooltips in the container foreground layer, hover tooltips and held item stacks occlude caps correctly. Hidden slots and
slots outside the container are skipped. The OpenGL state guard uses glPushAttrib and glPopAttrib with
OpenGlHelper.glBlendFunc so blend functions and other overlay state are restored without readbacks.

## Powder snow

Entities sink into powder snow, burning entities are extinguished, and the cold damages living
entities other than snow golems, with or without leather boots. An empty bucket picks it up, and the powder snow bucket
places it on the clicked face. Freezing ticks are tracked per entity and reset after leaving powder snow, so stacked
powder snow blocks do not double the damage rate. Patches generate on open snowy
mountain slopes only, in mountain biomes or from 32 blocks above the ground level of the world, with the noise
thresholds of the 26.4 material rules. Forests, plains and the ground under trees get none. From the inside the snow is
opaque, so a buried player sees nothing but snow.

Leather boots carry their wearer on top of powder snow and ease moving inside it. Sneaking or a fall from more than 2.5 blocks sinks in, the
sides and the bottom stay open, and holding jump inside climbs to the top. Flying players are not slowed.

While the player freezes, frost creeps over the edges of the screen. It is complete after seven seconds and melts twice as
fast. The `powderSnowFrostOverlay` option turns it off.

Trailblazer is a chestplate enchantment with three levels. Each level removes a quarter of the slowdown in powder snow.
Passable Leaves adds the same enchantment for leaves; with both mods installed there is only one, and
`trailblazerEnchantmentId` of Passable Leaves counts. The id must be the same on the server and its clients.

The powder snow block, bucket and frost textures come from Minecraft 26.4 and remain Mojang assets.

## Configuration

The MBUI configuration screen exposes every option, including gameplay lists, GUI options and debug logging. Changes
are staged, applied with `Apply`, saved to the Forge configuration file, and reflected in the UI. On a multiplayer
client the server sends its gameplay configuration on login and whenever it changes; the client applies it immediately
and restores the local configuration after leaving the server. Saving options there keeps the local gameplay values. Debug logging is off by default and all diagnostic messages go through the
mod's debug logger only when it is enabled.

## License

MIT License. See [LICENSE](LICENSE).
