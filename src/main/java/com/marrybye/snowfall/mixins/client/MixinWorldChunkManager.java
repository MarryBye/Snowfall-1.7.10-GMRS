package com.marrybye.snowfall.mixins.client;

import net.minecraft.world.biome.WorldChunkManager;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.marrybye.snowfall.Config;

/** Forces the client weather renderer to draw snow instead of rain in every biome during absolute winter. */
@Mixin(WorldChunkManager.class)
public class MixinWorldChunkManager {

    @Inject(method = "getTemperatureAtHeight", at = @At("HEAD"), cancellable = true)
    private void snowfall$getTemperatureAtHeight(float temperature, int height, CallbackInfoReturnable<Float> cir) {
        if (Config.enabled && Config.absoluteWinter) {
            cir.setReturnValue(0.0F);
        }
    }
}
