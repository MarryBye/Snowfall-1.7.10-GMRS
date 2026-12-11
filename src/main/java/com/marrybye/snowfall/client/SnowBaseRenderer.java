package com.marrybye.snowfall.client;

import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderBlocks;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.init.Blocks;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;
import net.minecraftforge.client.event.RenderWorldLastEvent;

import org.lwjgl.opengl.GL11;

import com.marrybye.snowfall.Config;
import com.marrybye.snowfall.common.world.SnowSupport;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;

/**
 * Draws a thin snow base underneath flowers, grass and fences. A real snow layer cannot share their block position,
 * so this visual layer gives the "snow under plants" look without replacing or breaking the plant.
 */
public class SnowBaseRenderer {

    private static final int RADIUS = 12;
    private RenderBlocks renderBlocks;

    @SubscribeEvent
    public void onRenderWorldLast(RenderWorldLastEvent event) {
        if (!Config.enabled || !Config.snowUnderPlants) {
            return;
        }
        Minecraft minecraft = Minecraft.getMinecraft();
        World world = minecraft.theWorld;
        if (world == null || minecraft.renderViewEntity == null) {
            return;
        }
        if (renderBlocks == null) {
            renderBlocks = new RenderBlocks(world);
        }
        renderBlocks.blockAccess = world;

        int playerX = MathHelper.floor_double(minecraft.renderViewEntity.posX);
        int playerY = MathHelper.floor_double(minecraft.renderViewEntity.posY);
        int playerZ = MathHelper.floor_double(minecraft.renderViewEntity.posZ);
        int minY = Math.max(1, playerY - 2);
        int maxY = Math.min(255, playerY + 5);

        GL11.glPushMatrix();
        GL11.glEnable(GL11.GL_TEXTURE_2D);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GL11.glDisable(GL11.GL_LIGHTING);
        minecraft.getTextureManager()
            .bindTexture(TextureMap.locationBlocksTexture);
        RenderHelper.disableStandardItemLighting();

        for (int dx = -RADIUS; dx <= RADIUS; dx++) {
            for (int dz = -RADIUS; dz <= RADIUS; dz++) {
                int x = playerX + dx;
                int z = playerZ + dz;
                for (int y = minY; y <= maxY; y++) {
                    if (!world.blockExists(x, y, z)) {
                        continue;
                    }
                    Block block = world.getBlock(x, y, z);
                    if (!SnowSupport.isPlantOrFence(block)) {
                        continue;
                    }
                    if (!SnowSupport.canSupportSnow(world, x, y - 1, z)) {
                        continue;
                    }
                    if (!SnowSupport.shouldShowSnowBase(world, x, y, z)) {
                        continue;
                    }
                    renderBlocks.setRenderBounds(0.0D, 0.0D, 0.0D, 1.0D, 0.125D, 1.0D);
                    renderBlocks.renderStandardBlock(Blocks.snow_layer, x, y, z);
                }
            }
        }

        RenderHelper.enableStandardItemLighting();
        GL11.glEnable(GL11.GL_LIGHTING);
        GL11.glDisable(GL11.GL_BLEND);
        GL11.glPopMatrix();
    }
}
