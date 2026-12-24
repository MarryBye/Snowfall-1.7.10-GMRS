package com.marrybye.snowfall.mixins.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.EntityRenderer;
import net.minecraft.world.World;
import net.minecraft.world.biome.BiomeGenBase;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.marrybye.snowfall.Config;
import com.marrybye.snowfall.common.world.SnowSupport;

/** Makes the drawn weather agree with the biomes where Snowfall lets snow settle. */
@Mixin(EntityRenderer.class)
public class MixinEntityRenderer {

    /**
     * Vanilla picks rain or snow by temperature alone. Some modded biomes, such as the Dead Forest of Biomes O' Plenty,
     * enable snow but stay above the snow temperature, so rain fell there while snow settled on the ground.
     */
    @WrapOperation(
        method = { "renderRainSnow", "addRainParticles" },
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/biome/BiomeGenBase;getFloatTemperature(III)F"),
        require = 0)
    private float snowfall$snowyBiomeWeather(BiomeGenBase biome, int x, int y, int z, Operation<Float> original) {
        return SnowSupport.weatherTemperature(Minecraft.getMinecraft().theWorld, x, z, original.call(biome, x, y, z));
    }

    /** Biomes excluded from Snowfall keep their own rain during absolute winter. */
    @ModifyExpressionValue(
        method = "renderRainSnow",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/biome/WorldChunkManager;getTemperatureAtHeight(FI)F"),
        require = 0)
    private float snowfall$excludedBiomeWeather(float temperature, @Local BiomeGenBase biome) {
        World world = Minecraft.getMinecraft().theWorld;
        return SnowSupport.isAbsoluteWinter(world) && SnowSupport.isExcludedDimensionBiome(biome) ? biome.temperature
            : temperature;
    }

    /** Suppresses rain splash particles during absolute winter; snow is drawn by the weather renderer instead. */
    @Inject(method = "addRainParticles", at = @At("HEAD"), cancellable = true)
    private void snowfall$addRainParticles(CallbackInfo ci) {
        if (Config.enabled && Config.absoluteWinter) {
            World world = Minecraft.getMinecraft().theWorld;
            if (world != null && SnowSupport.isAbsoluteWinter(world)) {
                ci.cancel();
            }
        }
    }
}
