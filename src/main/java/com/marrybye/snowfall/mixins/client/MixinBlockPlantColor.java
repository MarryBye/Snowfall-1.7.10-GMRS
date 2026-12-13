package com.marrybye.snowfall.mixins.client;

import net.minecraft.block.Block;
import net.minecraft.block.BlockBush;
import net.minecraft.block.BlockCrops;
import net.minecraft.block.BlockFlower;
import net.minecraft.block.BlockNetherWart;
import net.minecraft.block.BlockStem;
import net.minecraft.block.material.Material;
import net.minecraft.world.IBlockAccess;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.marrybye.snowfall.client.SnowClientWorld;
import com.marrybye.snowfall.common.world.SnowSupport;

/**
 * Flowers and modded plants inherit the plain white block colour, so their tint has to be injected on Block itself.
 * The pale tint only dims and cools the texture; the snow layer above the plant is drawn separately.
 */
@Mixin(Block.class)
public class MixinBlockPlantColor {

    @Inject(method = "colorMultiplier", at = @At("HEAD"), cancellable = true)
    private void snowfall$plantColor(IBlockAccess world, int x, int y, int z, CallbackInfoReturnable<Integer> cir) {
        Block self = (Block) (Object) this;
        if (self instanceof BlockCrops || self instanceof BlockStem || self instanceof BlockNetherWart) {
            return;
        }
        // Modded leaves that extend Block instead of BlockLeaves (Biomes O' Plenty's BlockBOPLeaves, for example)
        // still reach this inherited method. Treat them as leaves before testing the plant materials.
        if (SnowSupport.isLeafBlock(world, x, y, z, self)) {
            if (SnowSupport.shouldTintLeaves(world, SnowClientWorld.resolve(world), x, y, z)) {
                cir.setReturnValue(SnowSupport.LEAF_TINT);
            }
            return;
        }
        boolean isFlower = self instanceof BlockFlower;
        boolean isPlant = isFlower || self instanceof BlockBush
            || ((self.getMaterial() == Material.plants || self.getMaterial() == Material.vine) && !self.isOpaqueCube());
        if (!isPlant) {
            return;
        }
        if (SnowSupport.shouldTintPlants(world, SnowClientWorld.resolve(world), x, y, z)) {
            cir.setReturnValue(isFlower ? SnowSupport.FLOWER_TINT : SnowSupport.PLANT_TINT);
        }
    }
}
