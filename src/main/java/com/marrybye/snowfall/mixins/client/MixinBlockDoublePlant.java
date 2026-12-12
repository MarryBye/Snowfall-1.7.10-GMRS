package com.marrybye.snowfall.mixins.client;

import net.minecraft.block.BlockDoublePlant;
import net.minecraft.world.IBlockAccess;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.marrybye.snowfall.client.SnowClientWorld;
import com.marrybye.snowfall.common.world.SnowSupport;

/** Frosts double grass and ferns. Flowers keep their own colour and only receive the snow layer. */
@Mixin(BlockDoublePlant.class)
public class MixinBlockDoublePlant {

    @Inject(method = "colorMultiplier", at = @At("RETURN"), cancellable = true)
    private void snowfall$colorMultiplier(IBlockAccess world, int x, int y, int z,
        CallbackInfoReturnable<Integer> cir) {
        int meta = world.getBlockMetadata(x, y, z);
        int type = (meta & 8) != 0 ? world.getBlockMetadata(x, y - 1, z) & 7 : meta & 7;
        if (type != 2 && type != 3) {
            return;
        }
        if (SnowSupport.shouldTintPlants(world, SnowClientWorld.resolve(world), x, y, z)) {
            cir.setReturnValue(SnowSupport.PLANT_TINT);
        }
    }
}
