package com.marrybye.snowfall.mixins.client;

import net.minecraft.client.Minecraft;
import net.minecraft.world.biome.BiomeGenBase;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.marrybye.snowfall.common.world.SnowSupport;

/**
 * Angelica replaces the vanilla weather renderer, so {@link MixinEntityRenderer} never runs with it. Its columns sample
 * the temperature near sea level and derive the other heights themselves. Without Angelica this mixin has no target.
 */
@Pseudo
@Mixin(targets = "com.gtnewhorizons.angelica.render.WeatherColumns", remap = false)
public class MixinAngelicaWeather {

    @WrapOperation(
        method = "sample",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/biome/BiomeGenBase;getFloatTemperature(III)F",
            remap = true),
        remap = false,
        require = 0)
    private float snowfall$snowyBiomeWeather(BiomeGenBase biome, int x, int y, int z, Operation<Float> original) {
        return SnowSupport.weatherTemperature(Minecraft.getMinecraft().theWorld, x, z, original.call(biome, x, y, z));
    }
}
