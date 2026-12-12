# Snowfall

Winter for Minecraft 1.7.10 on the GT New Horizons stack. Snow builds up in layers, covers the ground under trees,
sits on leaves, and turns leaves white in cold biomes. Flowers, grass and fences become snow-covered blocks, so snow
can occupy the same block as in Snow Real Magic. Every screen gets falling snow and a small snow bank that grows while
the screen stays open. Powder snow and its bucket from the modern game generate in snowy biomes. Everything is
configurable in game, including absolute winter for the whole overworld. Absolute winter starts with snow already on
the terrain, but the weather still cycles normally unless `Force Snow Weather` is enabled.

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
| Config UI | 1.3.0 | [GitHub releases](https://github.com/MarryBye/ConfigUI-1.7.10-GMRS/releases) |

lwjgl3ify provides the Java 25 runtime and UniMixins provides Mixin; neither can be skipped. Config UI is our own
library, so download the release jar rather than adding it as a Gradle dependency.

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

## Powder snow

Powder snow has no collision. Entities sink into it, burning entities are extinguished, and the cold damages living
entities unless they wear leather boots or are snow golems. An empty bucket picks it up and the powder snow bucket
places it back. Patches generate in snowy biomes using the surface and under-surface noise thresholds from the 26.4
material rules.

The powder snow block and bucket textures come from Minecraft 26.4 and remain Mojang assets.

## License

See `LICENSE`.
