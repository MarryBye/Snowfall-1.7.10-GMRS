package com.marrybye.snowfall.mixins.late;

import net.minecraft.block.Block;
import net.minecraft.world.IBlockAccess;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.marrybye.snowfall.client.SnowClientWorld;
import com.marrybye.snowfall.common.world.SnowSupport;

/**
 * Biomes O' Plenty overrides {@code colorMultiplier} in its colorized leaves, foliage and vine classes, so the Block
 * and RenderBlocks hooks never see those calls. Loaded only from the late mixin loader when Biomes O' Plenty is
 * present on the client. {@code @Pseudo} keeps the optional target names out of the compile-time mixin validation;
 * both the development name and the SRG name are listed with remap = false so production jars match as well.
 */
@Pseudo
@Mixin(
    targets = { "biomesoplenty.common.blocks.BlockBOPColorizedLeaves", "biomesoplenty.common.blocks.BlockBOPFoliage",
        "biomesoplenty.common.blocks.BlockWisteria", "biomesoplenty.common.blocks.BlockTreeMoss",
        "biomesoplenty.common.blocks.BlockFlowerVine" })
public class MixinBopPlantColor {

    @Inject(
        method = { "colorMultiplier(Lnet/minecraft/world/IBlockAccess;III)I",
            "func_149720_d(Lnet/minecraft/world/IBlockAccess;III)I" },
        at = @At("RETURN"),
        cancellable = true,
        remap = false,
        require = 0)
    private void snowfall$bopColorMultiplier(IBlockAccess world, int x, int y, int z,
        CallbackInfoReturnable<Integer> cir) {
        Block self = (Block) (Object) this;
        SnowSupport.TintKind kind = SnowSupport
            .classifyTintablePlant(world, x, y, z, self, world.getBlockMetadata(x, y, z));
        if (kind == SnowSupport.TintKind.NONE) {
            return;
        }
        if (kind == SnowSupport.TintKind.LEAF) {
            if (SnowSupport.shouldTintLeaves(world, SnowClientWorld.resolve(world), x, y, z)) {
                cir.setReturnValue(SnowSupport.applyTint(cir.getReturnValue(), kind));
            }
            return;
        }
        if (SnowSupport.shouldTintPlants(world, SnowClientWorld.resolve(world), x, y, z)) {
            cir.setReturnValue(SnowSupport.applyTint(cir.getReturnValue(), kind));
        }
    }
}
