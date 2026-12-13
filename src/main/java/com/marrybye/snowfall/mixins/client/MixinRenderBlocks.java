package com.marrybye.snowfall.mixins.client;

import net.minecraft.block.Block;
import net.minecraft.block.BlockBush;
import net.minecraft.block.BlockCrops;
import net.minecraft.block.BlockFlower;
import net.minecraft.block.BlockNetherWart;
import net.minecraft.block.BlockStem;
import net.minecraft.block.material.Material;
import net.minecraft.client.renderer.RenderBlocks;
import net.minecraft.world.IBlockAccess;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import com.marrybye.snowfall.client.SnowClientWorld;
import com.marrybye.snowfall.common.world.SnowSupport;

/**
 * Covers renderers and modded blocks that override {@code colorMultiplier} without calling super. Leaves rendered as
 * standard blocks and plants rendered as crossed squares receive the frost tint here as well.
 */
@Mixin(RenderBlocks.class)
public class MixinRenderBlocks {

    @Redirect(
        method = "renderStandardBlock",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/block/Block;colorMultiplier(Lnet/minecraft/world/IBlockAccess;III)I"),
        require = 0)
    private int snowfall$leafColor(Block block, IBlockAccess world, int x, int y, int z) {
        boolean checked = false;
        if (SnowSupport.isLeafBlock(world, x, y, z, block)) {
            checked = true;
            if (SnowSupport.shouldTintLeaves(world, SnowClientWorld.resolve(world), x, y, z)) {
                return SnowSupport.LEAF_TINT;
            }
        }
        if (!checked) {
            return block.colorMultiplier(world, x, y, z);
        }
        SnowSupport.setSuppressBlockTint(true);
        try {
            return block.colorMultiplier(world, x, y, z);
        } finally {
            SnowSupport.setSuppressBlockTint(false);
        }
    }

    @Redirect(
        method = "renderCrossedSquares",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/block/Block;colorMultiplier(Lnet/minecraft/world/IBlockAccess;III)I"),
        require = 0)
    private int snowfall$plantColor(Block block, IBlockAccess world, int x, int y, int z) {
        boolean checked = false;
        if (!(block instanceof BlockCrops || block instanceof BlockStem || block instanceof BlockNetherWart)) {
            boolean isFlower = block instanceof BlockFlower;
            boolean isPlant = isFlower || block instanceof BlockBush
                || ((block.getMaterial() == Material.plants || block.getMaterial() == Material.vine)
                    && !block.isOpaqueCube());
            if (isPlant) {
                checked = true;
                if (SnowSupport.shouldTintPlants(world, SnowClientWorld.resolve(world), x, y, z)) {
                    return isFlower ? SnowSupport.FLOWER_TINT : SnowSupport.PLANT_TINT;
                }
            }
        }
        if (!checked) {
            return block.colorMultiplier(world, x, y, z);
        }
        SnowSupport.setSuppressBlockTint(true);
        try {
            return block.colorMultiplier(world, x, y, z);
        } finally {
            SnowSupport.setSuppressBlockTint(false);
        }
    }
}
