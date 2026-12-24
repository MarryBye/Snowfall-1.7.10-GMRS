package com.marrybye.snowfall.common.world;

import net.minecraft.world.World;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraft.world.biome.BiomeGenMesa;
import net.minecraftforge.common.BiomeDictionary;
import net.minecraftforge.common.BiomeDictionary.Type;

import com.marrybye.snowfall.Config;

import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.LoaderState;

/** Deserts get a sandstorm instead of rain. The storm itself is only drawn; both sides agree that no rain falls. */
public final class DesertWeather {

    /** Sandy biomes below this temperature, such as steppes, are grassland and keep their rain. */
    private static final float MIN_TEMPERATURE = 1.0F;

    private static final byte DESERT = 1;
    private static final byte OTHER = 2;
    /** Per biome id: 0 = unknown. Biome types do not change after loading. */
    private static final byte[] KIND = new byte[65536];

    private DesertWeather() {}

    /** True when bad weather in this biome is a sandstorm. */
    public static boolean isDesert(BiomeGenBase biome) {
        if (!Config.enabled || !Config.desertSandstorm || biome == null) {
            return false;
        }
        int id = biome.biomeID;
        if (id < 0 || id >= KIND.length) {
            return false;
        }
        byte kind = KIND[id];
        if (kind == 0) {
            // Mods still register their biome types while the game loads.
            if (!Loader.instance()
                .hasReachedState(LoaderState.AVAILABLE)) {
                return false;
            }
            kind = classify(biome) ? DESERT : OTHER;
            KIND[id] = kind;
        }
        return kind == DESERT;
    }

    /** True when a sandstorm blows over this column during bad weather. Absolute winter turns it into snowfall. */
    public static boolean isStormColumn(World world, int x, int z) {
        return isDesert(world.getBiomeGenForCoords(x, z)) && !SnowSupport.isExcludedDimension(world)
            && !SnowSupport.isSnowyBiome(world, x, z);
    }

    /** Mesas are dry red clay; their rare variants carry no biome type of their own, hence the class check. */
    private static boolean classify(BiomeGenBase biome) {
        return biome.temperature >= MIN_TEMPERATURE && is(biome, Type.SANDY)
            && (is(biome, Type.HOT) || is(biome, Type.DRY))
            && !is(biome, Type.NETHER)
            && !is(biome, Type.END)
            && !is(biome, Type.BEACH)
            && !is(biome, Type.OCEAN)
            && !is(biome, Type.RIVER)
            && !is(biome, Type.MESA)
            && !(biome instanceof BiomeGenMesa);
    }

    private static boolean is(BiomeGenBase biome, Type type) {
        return BiomeDictionary.isBiomeOfType(biome, type);
    }
}
