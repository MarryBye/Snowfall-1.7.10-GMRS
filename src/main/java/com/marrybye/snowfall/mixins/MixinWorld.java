package com.marrybye.snowfall.mixins;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.world.World;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.marrybye.snowfall.Config;
import com.marrybye.snowfall.common.world.SnowChunkStorage;
import com.marrybye.snowfall.common.world.SnowLogging;
import com.marrybye.snowfall.common.world.SnowSupport;

/**
 * Routes vanilla world snow and water-freeze checks through Snowfall's biome and absolute winter rules without
 * breaking vanilla snow or ice outside those rules. The temperature value is changed with ModifyExpressionValue
 * instead of a conflicting Redirect, and the original biome temperature is kept whenever Snowfall is disabled or the
 * biome is not snowy. Also converts snowlogged blocks that lose their block without a player (explosions, water,
 * fire, pistons) in the same tick.
 */
@Mixin(World.class)
public class MixinWorld {

    @ModifyExpressionValue(
        method = "canSnowAtBody",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/biome/BiomeGenBase;getFloatTemperature(III)F"))
    private float snowfall$snowTemperature(float original, @Local(argsOnly = true, ordinal = 0) int x,
        @Local(argsOnly = true, ordinal = 1) int y, @Local(argsOnly = true, ordinal = 2) int z) {
        World world = (World) (Object) this;
        if (Config.enabled && SnowSupport.isSnowyBiome(world, x, y, z)) {
            return -1.0F;
        }
        return original;
    }

    @ModifyExpressionValue(
        method = "canBlockFreezeBody",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/biome/BiomeGenBase;getFloatTemperature(III)F"))
    private float snowfall$freezeTemperature(float original, @Local(argsOnly = true, ordinal = 0) int x,
        @Local(argsOnly = true, ordinal = 2) int z) {
        return SnowSupport.freezeTemperature((World) (Object) this, x, z, original);
    }

    @Inject(method = "setBlock", at = @At("RETURN"))
    private void snowfall$convertSnowloggedBlock(int x, int y, int z, Block blockIn, int metadataIn, int flags,
        CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValue()) {
            return;
        }
        World world = (World) (Object) this;
        if (world.isRemote || !Config.enabled || !Config.snowLogging || !Config.realSnowLogging) {
            return;
        }
        // Almost every call ends here: the map lookup is cheaper than classifying the block.
        if (SnowChunkStorage.getLayers(world.provider.dimensionId, x, y, z) <= 0
            || SnowLogging.canHoldSnow(blockIn, metadataIn)) {
            return;
        }
        int layers = SnowLogging.takeLayersSilent(world, x, y, z);
        if (layers <= 0) {
            return;
        }
        if (blockIn.getMaterial() == Material.air) {
            SnowLogging.placeRealSnow(world, x, y, z, layers);
        } else if (SnowSupport.canSupportSnow(world, x, y, z)) {
            SnowLogging.placeRealSnow(world, x, y + 1, z, layers);
        } else {
            SnowLogging.dropSnowball(world, x, y, z, layers);
        }
        SnowLogging.sync(world, x, y, z);
    }
}
