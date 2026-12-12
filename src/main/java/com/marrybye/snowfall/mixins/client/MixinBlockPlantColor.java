package com.marrybye.snowfall.mixins.client;

import net.minecraft.block.Block;
import net.minecraft.block.BlockFlower;
import net.minecraft.world.IBlockAccess;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.marrybye.snowfall.client.SnowClientWorld;
import com.marrybye.snowfall.common.world.SnowSupport;

/**
 * Flowers inherit the plain white block colour, so their tint has to be injected on Block itself. The pale tint only
 * dims and cools the vanilla flower texture; the snow layer above the flower is drawn separately.
 */
@Mixin(Block.class)
public class MixinBlockPlantColor {

    @Inject(method = "colorMultiplier", at = @At("HEAD"), cancellable = true)
    private void snowfall$flowerColor(IBlockAccess world, int x, int y, int z, CallbackInfoReturnable<Integer> cir) {
        if (!((Object) this instanceof BlockFlower)) {
            return;
        }
        if (SnowSupport.shouldTintPlants(world, SnowClientWorld.resolve(world), x, y, z)) {
            cir.setReturnValue(SnowSupport.FLOWER_TINT);
        }
    }
}
