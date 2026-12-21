package com.marrybye.snowfall.mixins.client;

import net.minecraft.block.Block;
import net.minecraft.block.BlockDoublePlant;
import net.minecraft.world.IBlockAccess;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.marrybye.snowfall.client.SnowClientWorld;
import com.marrybye.snowfall.common.world.SnowSupport;

/** Frosts double grass and ferns with the plant blend and double flowers with the softer flower blend. */
@Mixin(BlockDoublePlant.class)
public class MixinBlockDoublePlant {

    @Inject(method = "colorMultiplier", at = @At("RETURN"), cancellable = true)
    private void snowfall$colorMultiplier(IBlockAccess world, int x, int y, int z,
        CallbackInfoReturnable<Integer> cir) {
        Block self = (Block) (Object) this;
        SnowSupport.TintKind kind = SnowSupport
            .classifyTintablePlant(world, x, y, z, self, world.getBlockMetadata(x, y, z));
        if (kind != SnowSupport.TintKind.NONE
            && SnowSupport.shouldTintPlants(world, SnowClientWorld.resolve(world), x, y, z)) {
            cir.setReturnValue(SnowSupport.applyTint(cir.getReturnValue(), kind));
        }
    }
}
