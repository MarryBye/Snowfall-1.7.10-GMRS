package com.marrybye.snowfall.client;

import net.minecraft.block.Block;
import net.minecraft.client.renderer.RenderBlocks;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.util.IIcon;
import net.minecraft.world.IBlockAccess;

import com.marrybye.snowfall.common.block.ModBlocks;

/**
 * Draws the walls of powder snow that are seen from the inside, so that nobody looks through the snow they are buried
 * in. Towards other powder snow and opaque blocks no wall is needed: their own faces look into the block.
 */
public final class PowderSnowInterior {

    private PowderSnowInterior() {}

    public static void render(RenderBlocks renderer, IBlockAccess access, Block block, int x, int y, int z) {
        IIcon icon = block.getIcon(0, 0);
        Tessellator tessellator = Tessellator.instance;
        tessellator.setBrightness(block.getMixedBrightnessForBlock(access, x, y, z));
        renderer.enableAO = false;
        renderer.setRenderBounds(0.0D, 0.0D, 0.0D, 1.0D, 1.0D, 1.0D);
        // Every wall is the opposite face of the neighbouring block, which looks inwards.
        if (isOpen(access, x, y - 1, z)) {
            tessellator.setColorOpaque_F(1.0F, 1.0F, 1.0F);
            renderer.renderFaceYPos(block, x, y - 1, z, icon);
        }
        if (isOpen(access, x, y + 1, z)) {
            tessellator.setColorOpaque_F(0.5F, 0.5F, 0.5F);
            renderer.renderFaceYNeg(block, x, y + 1, z, icon);
        }
        tessellator.setColorOpaque_F(0.8F, 0.8F, 0.8F);
        if (isOpen(access, x, y, z - 1)) {
            renderer.renderFaceZPos(block, x, y, z - 1, icon);
        }
        if (isOpen(access, x, y, z + 1)) {
            renderer.renderFaceZNeg(block, x, y, z + 1, icon);
        }
        tessellator.setColorOpaque_F(0.6F, 0.6F, 0.6F);
        if (isOpen(access, x - 1, y, z)) {
            renderer.renderFaceXPos(block, x - 1, y, z, icon);
        }
        if (isOpen(access, x + 1, y, z)) {
            renderer.renderFaceXNeg(block, x + 1, y, z, icon);
        }
    }

    private static boolean isOpen(IBlockAccess access, int x, int y, int z) {
        Block neighbour = access.getBlock(x, y, z);
        return neighbour != ModBlocks.powderSnow && !neighbour.isOpaqueCube();
    }
}
