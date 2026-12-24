package com.marrybye.snowfall.mixins.client;

import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderBlocks;
import net.minecraft.init.Blocks;
import net.minecraft.world.IBlockAccess;
import net.minecraftforge.client.ForgeHooksClient;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.marrybye.snowfall.Config;
import com.marrybye.snowfall.client.PowderSnowInterior;
import com.marrybye.snowfall.client.SnowBakedData;
import com.marrybye.snowfall.client.SnowRenderUtil;
import com.marrybye.snowfall.client.SnowShaderCompat;
import com.marrybye.snowfall.common.block.ModBlocks;
import com.marrybye.snowfall.common.world.SnowLogging;
import com.marrybye.snowfall.common.world.SnowSupport;

/**
 * Adds the fake snow layer to the chunk mesh right after the block it covers. Drawing it inside the chunk renderer
 * keeps it in the terrain lightmap pass instead of a separate full-bright pass. Only opaque pass 0 geometry receives
 * the snow; translucent blocks stay on the per-frame overlay so alpha sorting is not disturbed.
 * In visual mode the automatic snow base is baked here as well, which removes the per-frame world scan.
 */
@Mixin(RenderBlocks.class)
public class MixinRenderBlocksSnow {

    @Inject(method = "renderBlockByRenderType", at = @At("RETURN"))
    private void snowfall$renderPowderSnowInterior(Block block, int x, int y, int z,
        CallbackInfoReturnable<Boolean> cir) {
        RenderBlocks renderer = (RenderBlocks) (Object) this;
        if (block == ModBlocks.powderSnow && renderer.blockAccess != null && !renderer.hasOverrideBlockTexture()) {
            PowderSnowInterior.render(renderer, renderer.blockAccess, block, x, y, z);
        }
    }

    @Inject(method = "renderBlockByRenderType", at = @At("RETURN"), cancellable = true)
    private void snowfall$renderFakeSnow(Block block, int x, int y, int z, CallbackInfoReturnable<Boolean> cir) {
        if (!Config.enabled || !Config.snowLogging) {
            return;
        }
        // Not MinecraftForgeClient.getRenderPass(): that is the entity pass of the main thread, so chunk builder
        // threads
        // would skip the snow at random. Angelica keeps the world pass per thread.
        if (ForgeHooksClient.getWorldRenderPass() != 0) {
            return;
        }
        if (block == null || block.getRenderBlockPass() != 0) {
            return;
        }
        RenderBlocks renderer = (RenderBlocks) (Object) this;
        IBlockAccess access = renderer.blockAccess;
        if (access == null || access == Minecraft.getMinecraft().theWorld) {
            // Inventory and item rendering use the main world; only chunk meshing should bake the extra layer.
            return;
        }
        int metadata = access.getBlockMetadata(x, y, z);
        boolean real = Config.realSnowLogging;
        int layers;
        if (real) {
            if (!SnowLogging.canHoldSnow(block, metadata)) {
                return;
            }
            layers = SnowLogging.getLayers(access, x, y, z);
            if (layers <= 0) {
                return;
            }
            if (access.getBlock(x, y, z) == Blocks.air) {
                return;
            }
        } else {
            if (!SnowSupport.shouldRenderVisualBase(access, block, x, y, z, metadata)) {
                return;
            }
            layers = 1;
        }
        short previous = SnowShaderCompat.begin();
        try {
            SnowRenderUtil.render(renderer, access, x, y, z, layers);
        } finally {
            SnowShaderCompat.end(previous);
        }
        if (real) {
            SnowBakedData.mark(x, y, z);
        }
        // Make sure a tile entity block such as a chest with no other pass 0 geometry does not leave the sub-chunk
        // marked empty, which would discard the snow that was just baked into its mesh.
        cir.setReturnValue(true);
    }
}
