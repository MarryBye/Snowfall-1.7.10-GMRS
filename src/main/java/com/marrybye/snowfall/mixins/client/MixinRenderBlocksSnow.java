package com.marrybye.snowfall.mixins.client;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderBlocks;
import net.minecraft.world.IBlockAccess;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.marrybye.snowfall.Config;
import com.marrybye.snowfall.client.SnowBakedData;
import com.marrybye.snowfall.client.SnowRenderUtil;
import com.marrybye.snowfall.common.world.SnowLogging;

/**
 * Adds the fake snow layer to the chunk mesh right after the block it covers. Drawing it inside the chunk renderer
 * means Angelica/Celeritas encode it with the same smooth lighting as the terrain instead of a separate full-bright
 * pass.
 */
@Mixin(RenderBlocks.class)
public class MixinRenderBlocksSnow {

    @Inject(method = "renderBlockByRenderType", at = @At("RETURN"))
    private void snowfall$renderFakeSnow(Block block, int x, int y, int z, CallbackInfoReturnable<Boolean> cir) {
        if (!Config.enabled || !Config.snowLogging || !Config.realSnowLogging) {
            return;
        }
        RenderBlocks renderer = (RenderBlocks) (Object) this;
        IBlockAccess access = renderer.blockAccess;
        if (access == null || access == Minecraft.getMinecraft().theWorld) {
            // Inventory and item rendering use the main world; only chunk meshing should bake the extra layer.
            return;
        }
        int meta = access.getBlockMetadata(x, y, z);
        if (!SnowLogging.canHoldSnow(block, meta)) {
            return;
        }
        int layers = SnowLogging.getLayers(access, x, y, z);
        if (layers <= 0) {
            return;
        }
        if (access.getBlock(x, y - 1, z)
            .getMaterial() == Material.air) {
            return;
        }
        short previous = com.marrybye.snowfall.client.SnowShaderCompat.begin();
        try {
            SnowRenderUtil.render(renderer, access, x, y, z, layers);
        } finally {
            com.marrybye.snowfall.client.SnowShaderCompat.end(previous);
        }
        SnowBakedData.mark(x, y, z);
    }
}
