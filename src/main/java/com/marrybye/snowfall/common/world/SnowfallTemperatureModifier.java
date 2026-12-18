package com.marrybye.snowfall.common.world;

import net.minecraft.world.World;

import com.marrybye.snowfall.Config;
import com.marrybye.worldclimatecontroller.api.ClientTemperatureModifier;
import com.marrybye.worldclimatecontroller.api.TemperatureModifier;

/**
 * Absolute winter as a WCC temperature modifier. Snowfall no longer owns a separate temperature formula: WCC remains
 * the single temperature source and applies this modifier to world and client weather queries.
 */
public final class SnowfallTemperatureModifier implements TemperatureModifier, ClientTemperatureModifier {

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

    @Override
    public float modifyTemperature(float temperature, int height) {
        return Config.enabled && Config.absoluteWinter ? 0.0F : temperature;
    }
}
