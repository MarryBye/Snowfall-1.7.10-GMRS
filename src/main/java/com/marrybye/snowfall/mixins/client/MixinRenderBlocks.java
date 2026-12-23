package com.marrybye.snowfall.mixins.client;

import net.minecraft.block.Block;
import net.minecraft.client.renderer.RenderBlocks;
import net.minecraft.util.IIcon;
import net.minecraft.world.IBlockAccess;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.marrybye.snowfall.client.FrostedLeafIcons;
import com.marrybye.snowfall.client.SnowClientWorld;
import com.marrybye.snowfall.common.world.SnowSupport;

/**
 * Covers renderers and modded blocks that override {@code colorMultiplier} without calling super. Leaves rendered as
 * standard blocks and plants rendered as crossed squares receive the blended frost tint here as well.
 */
@Mixin(RenderBlocks.class)
public class MixinRenderBlocks {

    /** A colour cannot whiten a texture that is green itself, so such leaves get a frosted copy of it. */
    @Inject(
        method = "getBlockIcon(Lnet/minecraft/block/Block;Lnet/minecraft/world/IBlockAccess;IIII)Lnet/minecraft/util/IIcon;",
        at = @At("RETURN"),
        cancellable = true,
        require = 0)
    private void snowfall$frostedLeafIcon(Block block, IBlockAccess world, int x, int y, int z, int side,
        CallbackInfoReturnable<IIcon> cir) {
        IIcon frosted = FrostedLeafIcons.get(cir.getReturnValue());
        if (frosted != null && SnowSupport.shouldTintLeaves(world, SnowClientWorld.resolve(world), x, y, z)) {
            cir.setReturnValue(frosted);
        }
    }

    @Redirect(
        method = "renderStandardBlock",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/block/Block;colorMultiplier(Lnet/minecraft/world/IBlockAccess;III)I"),
        require = 0)
    private int snowfall$leafColor(Block block, IBlockAccess world, int x, int y, int z) {
        int base = SnowSupport.baseColor(block, world, x, y, z);
        int metadata = world.getBlockMetadata(x, y, z);
        SnowSupport.TintKind kind = SnowSupport.classifyTintablePlant(world, x, y, z, block, metadata);
        if (kind == SnowSupport.TintKind.NONE) {
            return base;
        }
        boolean tinted = kind == SnowSupport.TintKind.LEAF
            ? SnowSupport.shouldTintLeaves(world, SnowClientWorld.resolve(world), x, y, z)
            : SnowSupport.shouldTintPlants(world, SnowClientWorld.resolve(world), x, y, z);
        return tinted ? SnowSupport.applyTint(base, kind) : base;
    }

    @Redirect(
        method = "renderCrossedSquares",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/block/Block;colorMultiplier(Lnet/minecraft/world/IBlockAccess;III)I"),
        require = 0)
    private int snowfall$plantColor(Block block, IBlockAccess world, int x, int y, int z) {
        int base = SnowSupport.baseColor(block, world, x, y, z);
        int metadata = world.getBlockMetadata(x, y, z);
        SnowSupport.TintKind kind = SnowSupport.classifyTintablePlant(world, x, y, z, block, metadata);
        if (kind != SnowSupport.TintKind.NONE && kind != SnowSupport.TintKind.LEAF
            && SnowSupport.shouldTintPlants(world, SnowClientWorld.resolve(world), x, y, z)) {
            return SnowSupport.applyTint(base, kind);
        }
        return base;
    }
}
