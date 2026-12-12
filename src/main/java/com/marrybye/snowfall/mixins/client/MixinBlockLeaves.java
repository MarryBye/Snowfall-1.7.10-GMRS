package com.marrybye.snowfall.mixins.client;

import net.minecraft.block.BlockLeaves;
import net.minecraft.world.IBlockAccess;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.marrybye.snowfall.Config;
import com.marrybye.snowfall.common.world.SnowSupport;

/** White foliage colour in snowy biomes and on snow-covered leaves. */
@Mixin(BlockLeaves.class)
public class MixinBlockLeaves {

    @Inject(method = "colorMultiplier", at = @At("RETURN"), cancellable = true)
    private void snowfall$colorMultiplier(IBlockAccess world, int x, int y, int z,
        CallbackInfoReturnable<Integer> cir) {
        if (SnowSupport.shouldTintLeaves(world, x, y, z)) {
            cir.setReturnValue(SnowSupport.LEAF_TINT);
        }
    }

    @Inject(method = "getBlockColor", at = @At("RETURN"), cancellable = true)
    private void snowfall$getBlockColor(CallbackInfoReturnable<Integer> cir) {
        if (Config.enabled && Config.snowyLeaves && Config.absoluteWinter) {
            cir.setReturnValue(SnowSupport.LEAF_TINT);
        }
    }

    @Inject(method = "getRenderColor", at = @At("RETURN"), cancellable = true)
    private void snowfall$getRenderColor(int meta, CallbackInfoReturnable<Integer> cir) {
        if (Config.enabled && Config.snowyLeaves && Config.absoluteWinter) {
            cir.setReturnValue(SnowSupport.LEAF_TINT);
        }
    }
}
