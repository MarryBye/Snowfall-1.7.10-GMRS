package com.marrybye.snowfall.mixins.client;

import net.minecraft.block.BlockGrass;
import net.minecraft.util.IIcon;
import net.minecraft.world.IBlockAccess;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.marrybye.snowfall.Config;
import com.marrybye.snowfall.common.world.SnowLogging;
import com.marrybye.snowfall.common.world.SnowSupport;

/**
 * The grass block underneath a snowlogged plant is covered by snow, but vanilla only uses the snowed side texture when
 * the block above is a real snow block. Treat the fake snow map as snow as well so the ground does not stay green.
 */
@Mixin(BlockGrass.class)
public class MixinBlockGrass {

    @Shadow
    private IIcon field_149993_M;

    @Inject(
        method = "getIcon(Lnet/minecraft/world/IBlockAccess;IIII)Lnet/minecraft/util/IIcon;",
        at = @At("HEAD"),
        cancellable = true)
    private void snowfall$snowySide(IBlockAccess world, int x, int y, int z, int side,
        CallbackInfoReturnable<IIcon> cir) {
        if (side <= 1 || !Config.enabled || !Config.snowLogging) {
            return;
        }
        if (SnowLogging.getLayers(world, x, y + 1, z) > 0) {
            cir.setReturnValue(field_149993_M);
            return;
        }
        if (!Config.realSnowLogging && Config.visualSnowCover && SnowSupport.hasSnowAround(world, x, y + 1, z)) {
            cir.setReturnValue(field_149993_M);
        }
    }
}
