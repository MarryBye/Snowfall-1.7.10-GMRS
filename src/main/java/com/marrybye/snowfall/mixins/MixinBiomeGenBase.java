package com.marrybye.snowfall.mixins;

import net.minecraft.world.biome.BiomeGenBase;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.marrybye.snowfall.Config;

/** Makes every biome report snowfall under absolute winter without changing the biome itself. */
@Mixin(BiomeGenBase.class)
public class MixinBiomeGenBase {

    @Inject(method = "getEnableSnow", at = @At("HEAD"), cancellable = true)
    private void snowfall$getEnableSnow(CallbackInfoReturnable<Boolean> cir) {
        if (Config.enabled && Config.absoluteWinter) {
            cir.setReturnValue(true);
        }
    }
}
