package com.marrybye.snowfall.mixins.client;

import net.minecraft.block.Block;
import net.minecraft.block.BlockLilyPad;
import net.minecraft.block.BlockReed;
import net.minecraft.block.BlockVine;
import net.minecraft.world.IBlockAccess;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.marrybye.snowfall.client.SnowClientWorld;
import com.marrybye.snowfall.common.world.SnowSupport;

/**
 * Vines, sugar cane and lily pads override {@code colorMultiplier} themselves, so the Block hook never sees them. They
 * receive the blended plant frost tint here when snow rests on them or they sit on an open snowy column.
 */
@Mixin({ BlockVine.class, BlockReed.class, BlockLilyPad.class })
public class MixinBlockFoliageOverrides {

    @Inject(method = "colorMultiplier", at = @At("RETURN"), cancellable = true)
    private void snowfall$foliageColor(IBlockAccess world, int x, int y, int z, CallbackInfoReturnable<Integer> cir) {
        Block self = (Block) (Object) this;
        SnowSupport.TintKind kind = SnowSupport
            .classifyTintablePlant(world, x, y, z, self, world.getBlockMetadata(x, y, z));
        if (kind != SnowSupport.TintKind.NONE
            && SnowSupport.shouldTintPlants(world, SnowClientWorld.resolve(world), x, y, z)) {
            cir.setReturnValue(SnowSupport.applyTint(cir.getReturnValue(), kind));
        }
    }
}
