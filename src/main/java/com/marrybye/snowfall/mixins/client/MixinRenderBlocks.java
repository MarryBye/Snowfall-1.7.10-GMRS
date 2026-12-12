package com.marrybye.snowfall.mixins.client;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.client.renderer.RenderBlocks;
import net.minecraft.world.IBlockAccess;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import com.marrybye.snowfall.client.SnowClientWorld;
import com.marrybye.snowfall.common.world.SnowSupport;

/**
 * Covers renderers that do not go through BlockLeaves#colorMultiplier directly. Leaves rendered as a standard block
 * receive the snow tint here as well.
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
        if (block.getMaterial() == Material.leaves) {
            if (SnowSupport.shouldTintLeaves(world, SnowClientWorld.resolve(world), x, y, z)) {
                return SnowSupport.LEAF_TINT;
            }
        }
        return block.colorMultiplier(world, x, y, z);
    }
}
