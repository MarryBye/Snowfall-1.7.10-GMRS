package com.marrybye.snowfall.mixins;

import net.minecraft.world.biome.BiomeGenBase;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.marrybye.snowfall.common.world.DesertWeather;

/**
 * Modded deserts often forget to disable rain. This one answer decides drawn rain, wetness, cauldrons and lightning.
 */
@Mixin(BiomeGenBase.class)
public class MixinBiomeRain {

    @Inject(method = "canSpawnLightningBolt", at = @At("HEAD"), cancellable = true)
    private void snowfall$noRainInDeserts(CallbackInfoReturnable<Boolean> cir) {
        if (DesertWeather.isDesert((BiomeGenBase) (Object) this)) {
            cir.setReturnValue(false);
        }
    }
}
