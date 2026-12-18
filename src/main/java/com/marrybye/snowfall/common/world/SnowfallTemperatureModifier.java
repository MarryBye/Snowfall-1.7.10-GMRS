package com.marrybye.snowfall.common.world;

import net.minecraft.world.World;

import com.marrybye.snowfall.Config;
import com.marrybye.worldclimatecontroller.api.TemperatureModifier;

/**
 * Absolute winter as a WCC temperature modifier. Snowfall no longer owns a separate temperature formula: WCC remains
 * the single temperature source and applies this modifier to world snow/freezing and client weather queries.
 */
public final class SnowfallTemperatureModifier implements TemperatureModifier {

    @Override
    public float modifyTemperature(World world, int blockX, int blockY, int blockZ, float baseTemperature) {
        if (Config.enabled && Config.absoluteWinter
            && world != null
            && world.provider != null
            && world.provider.dimensionId == 0
            && !world.provider.hasNoSky) {
            return -1.0F;
        }
        return baseTemperature;
    }
}
