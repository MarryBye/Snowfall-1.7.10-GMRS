package com.marrybye.snowfall.mixins.client;

import net.minecraft.client.Minecraft;
import net.minecraft.world.biome.BiomeGenBase;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.marrybye.snowfall.common.world.SnowSupport;

/**
 * Lets the client weather renderer draw snowfall in every biome under absolute winter. This must stay client-only and
 * inactive while no world is loaded: Forge's BiomeDictionary postInit calls getEnableSnow while auto-classifying
 * vanilla and modded biomes, and returning true there permanently marks warm biomes as snowy for the rest of the
 * process.
 */
@Mixin(BiomeGenBase.class)
public class MixinBiomeGenBase {

    @Inject(method = "getEnableSnow", at = @At("HEAD"), cancellable = true)
    private void snowfall$getEnableSnow(CallbackInfoReturnable<Boolean> cir) {
        Minecraft minecraft = Minecraft.getMinecraft();
        if (minecraft == null || minecraft.theWorld == null) {
            return;
        }
        if (SnowSupport.isAbsoluteWinter(minecraft.theWorld)
            && !SnowSupport.isExcludedDimensionBiome((BiomeGenBase) (Object) this)) {
            cir.setReturnValue(true);
        }
    }
}
