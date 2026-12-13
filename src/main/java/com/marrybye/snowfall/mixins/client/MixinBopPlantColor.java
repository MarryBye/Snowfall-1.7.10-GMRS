package com.marrybye.snowfall.mixins.client;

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
 * and RenderBlocks hooks never see those calls. The targets are resolved by name and the mixin is pseudo, which keeps
 * Snowfall loadable without Biomes O' Plenty.
 */
@Pseudo
@Mixin(
    targets = { "biomesoplenty.common.blocks.BlockBOPColorizedLeaves", "biomesoplenty.common.blocks.BlockBOPFoliage",
        "biomesoplenty.common.blocks.BlockWisteria", "biomesoplenty.common.blocks.BlockTreeMoss",
        "biomesoplenty.common.blocks.BlockFlowerVine" })
public class MixinBopPlantColor {

    @Inject(method = "colorMultiplier", at = @At("RETURN"), cancellable = true)
    private void snowfall$bopColorMultiplier(IBlockAccess world, int x, int y, int z,
        CallbackInfoReturnable<Integer> cir) {
        Block self = (Block) (Object) this;
        if (SnowSupport.isLeafBlock(world, x, y, z, self)) {
            if (SnowSupport.shouldTintLeaves(world, SnowClientWorld.resolve(world), x, y, z)) {
                cir.setReturnValue(SnowSupport.LEAF_TINT);
            }
            return;
        }
        if (SnowSupport.shouldTintPlants(world, SnowClientWorld.resolve(world), x, y, z)) {
            cir.setReturnValue(SnowSupport.PLANT_TINT);
        }
    }
}
