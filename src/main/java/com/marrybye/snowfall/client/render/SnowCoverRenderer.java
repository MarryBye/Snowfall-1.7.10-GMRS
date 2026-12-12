package com.marrybye.snowfall.client.render;

import net.minecraft.block.Block;
import net.minecraft.block.BlockFence;
import net.minecraft.client.renderer.RenderBlocks;
import net.minecraft.init.Blocks;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.IBlockAccess;

import org.lwjgl.opengl.GL11;

import com.marrybye.snowfall.common.block.BlockSnowyFence;
import com.marrybye.snowfall.common.tile.TileEntitySnowCover;

import cpw.mods.fml.client.registry.ISimpleBlockRenderingHandler;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/** Renders the hidden plant or fence together with the snow layer in the same block. */
@SideOnly(Side.CLIENT)
public class SnowCoverRenderer implements ISimpleBlockRenderingHandler {

    private final int renderId;

    public SnowCoverRenderer(int renderId) {
        this.renderId = renderId;
    }

    @Override
    public void renderInventoryBlock(Block block, int metadata, int modelId, RenderBlocks renderer) {}

    @Override
    public boolean renderWorldBlock(IBlockAccess world, int x, int y, int z, Block block, int modelId,
        RenderBlocks renderer) {
        if (modelId != renderId) {
            return false;
        }
        TileEntitySnowCover cover = tile(world, x, y, z);
        int layers = cover == null ? 1 : Math.max(1, cover.getLayers());

        if (block instanceof BlockSnowyFence) {
            renderer.renderBlockFence((BlockFence) block, x, y, z);
            renderSnow(renderer, x, y, z, 1.5F, Math.min(0.25D, layers * 0.125D));
        } else {
            if (cover != null && cover.getOriginal() != null) {
                renderer.renderBlockByRenderType(cover.getOriginal(), x, y, z);
            }
            renderSnow(renderer, x, y, z, 0.0F, Math.min(0.25D, layers * 0.125D));
        }
        return true;
    }

    private void renderSnow(RenderBlocks renderer, int x, int y, int z, float offsetY, double height) {
        GL11.glPushMatrix();
        GL11.glTranslatef(0.0F, offsetY, 0.0F);
        renderer.setRenderBounds(0.0D, 0.0D, 0.0D, 1.0D, height, 1.0D);
        renderer.renderStandardBlock(Blocks.snow_layer, x, y, z);
        renderer.setRenderBounds(0.0D, 0.0D, 0.0D, 1.0D, 1.0D, 1.0D);
        GL11.glPopMatrix();
    }

    @Override
    public boolean shouldRender3DInInventory(int modelId) {
        return false;
    }

    @Override
    public int getRenderId() {
        return renderId;
    }

    private TileEntitySnowCover tile(IBlockAccess world, int x, int y, int z) {
        TileEntity tile = world.getTileEntity(x, y, z);
        return tile instanceof TileEntitySnowCover ? (TileEntitySnowCover) tile : null;
    }
}
