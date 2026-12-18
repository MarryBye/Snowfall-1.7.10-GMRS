# Snowfall

Winter for Minecraft 1.7.10 on the GT New Horizons stack. Snow builds up in layers, covers the ground under trees,
sits on leaves, and tints leaves, tall grass and flowers in snowy biomes or while snow rests on them or falls. Flowers,
grass, fences, fence gates, walls, glass panes, iron bars, doors, anvils and chests are snowlogged like in Snow Real
Magic: the original block stays in the world and a diggable visual snow layer sits on top of it. Sneak-right-click with
a shovel to remove one layer and collect snowballs. Chests and other blocks with tile entities get a decorative snow
base when all four sides are covered in snow. Every screen gets falling snow, a snow cap over its buttons, panels,
text fields, inventory slots and supported modded widgets, and a bank that slowly piles up along the bottom edge in
random hills; the in-game HUD hotbar and experience bar also get snow caps, and the bank resets when the screen is
reopened. Powder snow and its bucket from the modern game generate in snowy biomes. Everything is configurable in
game, including absolute winter for the whole overworld. A world created with absolute winter starts with frozen
surface water, quenched surface lava and snow everywhere; afterwards snow accumulates only while it is snowing. The
weather still cycles normally unless `Force Snow Weather` is enabled.

## Requirements

Snowfall runs on Minecraft 1.7.10 with Forge 10.13.4.1614 and the GT New Horizons runtime stack. Every entry below is
mandatory: the mod does not work without it.

| Dependency | Minimum version | Manual download |
| --- | --- | --- |
| Minecraft Forge | 10.13.4.1614 | [Forge 1.7.10 downloads](https://files.minecraftforge.net/net/minecraftforge/forge/index_1.7.10.html) |
| lwjgl3ify | 3.1.1 | [Modrinth](https://modrinth.com/mod/lwjgl3ify) |
| UniMixins | 0.3.2-all | [Modrinth](https://modrinth.com/mod/unimixins) |
| GTNHLib | 0.12.17 | [Modrinth](https://modrinth.com/mod/gtnhlib) |
| Hodgepodge | 2.8.23 | [Modrinth](https://modrinth.com/mod/hodgepodge) |
| Angelica | 2.2.52 | [Modrinth](https://modrinth.com/mod/angelica) |
| MBUI | 2.1.0 | [GitHub releases](https://github.com/MarryBye/MBUI-1.7.10-GMRS/releases) |
| WorldClimateController | 0.2.1 | [GitHub releases](https://github.com/MarryBye/WorldClimateController-1.7.10-GMRS/releases) |

WorldClimateController owns the single temperature map, snow/freezing decisions, client weather temperature hook and
seasonal modifier registry; Snowfall registers its absolute-winter mode as a WCC temperature modifier and owns the
seasonal snow coverage, powder snow, tinting and rendering on top of those decisions. lwjgl3ify provides the Java 25
runtime and UniMixins provides Mixin; neither can be skipped. MBUI and WorldClimateController are our own
library, so download the release jar rather than adding it as a Gradle dependency.

Optional integrations: Not Enough Items, Backhand, Et Futurum Requiem and Xaero's Minimap. They are detected at
runtime and are not required to play; snow caps follow their widgets, the offhand hotbar slot and the minimap frame,
and stay hidden while a HUD element is hidden.

## Installation

### From a release

1. Download `Snowfall-<version>-1.7.10-GMRS.jar` from
   [Releases](https://github.com/MarryBye/Snowfall-1.7.10-GMRS/releases). The plain jar is the playable one; the
   `-dev` and `-sources` jars are not.
2. Put it in the `mods/` folder of the instance.
3. Add every dependency from the table above to the same `mods/` folder.
4. Start the game with Forge 1.7.10.

### From source

1. Install JDK 25. The build pins it in `.java-version` and `gradle/gradle-daemon-jvm.properties`.
2. Build the mod:

   ```bash
   ./gradlew build
   ```

3. The playable jar is written to `build/libs/` as `Snowfall-<version>-1.7.10-GMRS.jar`. Gradle resolves the
   dependencies from `dependencies.gradle`; assets are part of the repository, so the build downloads nothing else.
   Do not place dependency jars in `libs/`.
4. `./gradlew runClient` starts a development client with the dependencies already on the classpath.

## Snowlogging

Snowlogging keeps the original block in the world. Right-click a flower, grass, fence, fence gate, wall, glass pane,
iron bars, door, anvil or chest with a snow layer to add a visual snow layer; the depth is stored in world saved data,
not in a tile entity. The block keeps its collision, fence connections, redstone, door logic, chest inventory and
anvil GUI. Sneak-right-click with a shovel to remove one layer; snowballs drop as items. A normal right-click still
opens the chest or door, and a plain left-click does not dig the snow. A single layer has no collision; from the second
layer the snow adds collision, so the player can walk up onto it. Grass underneath a snowlogged block renders its
snowy side texture. Breaking a snowcovered block leaves its snow in the world as a real snow layer. A block placed in
the same position as a real snow layer inherits that snow: snowloggable blocks get a map base, other full blocks get a
snow layer on top. A chest or fence keeps its base when the block below it is broken.

Doors, fence gates and the lower half of a double plant are treated as one target. The `Real Snowlogging` option
switches between this interactive snow map and a fully automatic visual mode that draws a snow base under every
supported block when all four horizontal sides carry snow, without storing or changing anything. The automatic base is
disabled while real snowlogging is on.

## Powder snow

Powder snow has no collision. Entities sink into it, burning entities are extinguished, and the cold damages living
entities unless they wear leather boots or are snow golems. An empty bucket picks it up and the powder snow bucket
places it back. Patches generate in snowy biomes using the surface and under-surface noise thresholds from the 26.4
material rules.

The powder snow block and bucket textures come from Minecraft 26.4 and remain Mojang assets.

## License

See `LICENSE`.
