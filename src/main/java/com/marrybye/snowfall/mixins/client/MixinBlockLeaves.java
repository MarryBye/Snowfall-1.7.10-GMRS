package com.marrybye.snowfall.mixins.client;

import net.minecraft.block.BlockLeaves;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.marrybye.snowfall.client.SnowClientWorld;
import com.marrybye.snowfall.common.world.SnowSupport;

/**
 * Keeps the vanilla leaf texture and only tints it while the canopy is covered by snow or snow is falling on it. The
 * block colour hooks without coordinates are deliberately not touched: they would whiten leaves in the inventory and
 * on every leaf in the world as soon as absolute winter is on.
 */
@Mixin(BlockLeaves.class)
public class MixinBlockLeaves {

    @Inject(method = "colorMultiplier", at = @At("RETURN"), cancellable = true)
    private void snowfall$colorMultiplier(IBlockAccess world, int x, int y, int z,
        CallbackInfoReturnable<Integer> cir) {
        World weatherWorld = SnowClientWorld.resolve(world);
        if (SnowSupport.shouldTintLeaves(world, weatherWorld, x, y, z)) {
            cir.setReturnValue(SnowSupport.LEAF_TINT);
        }
    }
}
