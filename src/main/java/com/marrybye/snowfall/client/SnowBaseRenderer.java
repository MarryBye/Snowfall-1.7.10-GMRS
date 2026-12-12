package com.marrybye.snowfall.client;

import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.init.Blocks;
import net.minecraft.util.IIcon;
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
    private static final double HEIGHT = 0.125D;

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
        IIcon icon = Blocks.snow_layer.getIcon(1, 0);
        if (icon == null) {
            return;
        }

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
        GL11.glDisable(GL11.GL_CULL_FACE);
        minecraft.getTextureManager()
            .bindTexture(TextureMap.locationBlocksTexture);

        Tessellator tessellator = Tessellator.instance;
        tessellator.startDrawingQuads();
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
                    addSnowBase(tessellator, world, icon, x, y, z);
                }
            }
        }
        tessellator.draw();

        GL11.glEnable(GL11.GL_CULL_FACE);
        GL11.glEnable(GL11.GL_LIGHTING);
        GL11.glDisable(GL11.GL_BLEND);
        GL11.glPopMatrix();
    }

    private void addSnowBase(Tessellator tessellator, World world, IIcon icon, int x, int y, int z) {
        double minU = icon.getMinU();
        double maxU = icon.getMaxU();
        double minV = icon.getMinV();
        double maxV = icon.getMaxV();
        double top = y + HEIGHT;

        tessellator.setBrightness(world.getLightBrightnessForSkyBlocks(x, y + 1, z, 0));
        tessellator.setColorOpaque_F(1.0F, 1.0F, 1.0F);

        // Top
        tessellator.addVertexWithUV(x, top, z, minU, minV);
        tessellator.addVertexWithUV(x, top, z + 1, minU, maxV);
        tessellator.addVertexWithUV(x + 1, top, z + 1, maxU, maxV);
        tessellator.addVertexWithUV(x + 1, top, z, maxU, minV);

        tessellator.setBrightness(world.getLightBrightnessForSkyBlocks(x, y, z, 0));

        // North and south
        tessellator.addVertexWithUV(x, top, z, minU, minV);
        tessellator.addVertexWithUV(x + 1, top, z, maxU, minV);
        tessellator.addVertexWithUV(x + 1, y, z, maxU, maxV);
        tessellator.addVertexWithUV(x, y, z, minU, maxV);

        tessellator.addVertexWithUV(x + 1, top, z + 1, minU, minV);
        tessellator.addVertexWithUV(x, top, z + 1, maxU, minV);
        tessellator.addVertexWithUV(x, y, z + 1, maxU, maxV);
        tessellator.addVertexWithUV(x + 1, y, z + 1, minU, maxV);

        // West and east
        tessellator.addVertexWithUV(x, top, z + 1, minU, minV);
        tessellator.addVertexWithUV(x, top, z, maxU, minV);
        tessellator.addVertexWithUV(x, y, z, maxU, maxV);
        tessellator.addVertexWithUV(x, y, z + 1, minU, maxV);

        tessellator.addVertexWithUV(x + 1, top, z, minU, minV);
        tessellator.addVertexWithUV(x + 1, top, z + 1, maxU, minV);
        tessellator.addVertexWithUV(x + 1, y, z + 1, maxU, maxV);
        tessellator.addVertexWithUV(x + 1, y, z, minU, maxV);
    }
}
