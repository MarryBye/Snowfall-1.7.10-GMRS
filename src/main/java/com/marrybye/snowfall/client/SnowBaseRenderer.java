package com.marrybye.snowfall.client;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.entity.Entity;
import net.minecraft.init.Blocks;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.IIcon;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;
import net.minecraftforge.client.event.RenderWorldLastEvent;

import org.lwjgl.opengl.GL11;

import com.marrybye.snowfall.Config;
import com.marrybye.snowfall.common.world.SnowLogging;
import com.marrybye.snowfall.common.world.SnowSupport;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;

/**
 * Draws the snow that shares a block with a plant, fence, door or anvil, plus the decorative snow under chests and
 * other full blocks with tile entities.
 */
public class SnowBaseRenderer {

    private static final int RADIUS = 12;
    private static final double LAYER_HEIGHT = 0.125D;
    private static final double FAKE_INSET = 0.002D;

    @SubscribeEvent
    public void onRenderWorldLast(RenderWorldLastEvent event) {
        if (!Config.enabled) {
            return;
        }
        Minecraft minecraft = Minecraft.getMinecraft();
        World world = minecraft.theWorld;
        Entity view = minecraft.renderViewEntity;
        if (world == null || view == null) {
            return;
        }
        IIcon icon = Blocks.snow_layer.getIcon(1, 0);
        if (icon == null) {
            return;
        }

        int playerX = MathHelper.floor_double(view.posX);
        int playerZ = MathHelper.floor_double(view.posZ);
        double offsetX = RenderManager.renderPosX;
        double offsetY = RenderManager.renderPosY;
        double offsetZ = RenderManager.renderPosZ;

        GL11.glPushAttrib(GL11.GL_ENABLE_BIT);
        GL11.glPushMatrix();
        GL11.glEnable(GL11.GL_TEXTURE_2D);
        GL11.glDisable(GL11.GL_LIGHTING);
        GL11.glDisable(GL11.GL_CULL_FACE);
        GL11.glDisable(GL11.GL_BLEND);
        minecraft.getTextureManager()
            .bindTexture(TextureMap.locationBlocksTexture);

        Tessellator tessellator = Tessellator.instance;
        tessellator.startDrawingQuads();
        for (int dx = -RADIUS; dx <= RADIUS; dx++) {
            for (int dz = -RADIUS; dz <= RADIUS; dz++) {
                int x = playerX + dx;
                int z = playerZ + dz;
                int surface = world.getHeightValue(x, z);
                if (surface <= 0) {
                    continue;
                }
                int maxY = Math.min(255, surface + 1);
                int minY = Math.max(1, surface - 16);
                for (int y = minY; y <= maxY; y++) {
                    Block block = world.getBlock(x, y, z);
                    int layers = 0;
                    if (SnowLogging.isSnowloggable(block)) {
                        layers = SnowLogging.getLayers(world, x, y, z);
                    }
                    if (layers > 0) {
                        double height = Math.min(1.0D, layers * LAYER_HEIGHT);
                        addSnow(tessellator, world, icon, x, y, z, 0.0D, height, offsetX, offsetY, offsetZ);
                        continue;
                    }
                    if (!Config.visualSnowCover || SnowLogging.isSnowloggable(block)) {
                        continue;
                    }
                    if (block.getMaterial() == Material.air) {
                        continue;
                    }
                    int meta = world.getBlockMetadata(x, y, z);
                    if (!block.hasTileEntity(meta)) {
                        continue;
                    }
                    AxisAlignedBB box = block.getCollisionBoundingBoxFromPool(world, x, y, z);
                    if (box == null || box.maxY < 0.999D) {
                        continue;
                    }
                    if (!SnowSupport.hasSnowAround(world, x, y, z)) {
                        continue;
                    }
                    addSnow(tessellator, world, icon, x, y, z, FAKE_INSET, LAYER_HEIGHT, offsetX, offsetY, offsetZ);
                }
            }
        }
        tessellator.draw();

        GL11.glPopMatrix();
        GL11.glPopAttrib();
    }

    private void addSnow(Tessellator tessellator, World world, IIcon icon, int x, int y, int z, double inset,
        double height, double offsetX, double offsetY, double offsetZ) {
        double minU = icon.getMinU();
        double maxU = icon.getMaxU();
        double minV = icon.getMinV();
        double maxV = icon.getMaxV();
        double x0 = x - offsetX + inset;
        double x1 = x - offsetX + 1.0D - inset;
        double z0 = z - offsetZ + inset;
        double z1 = z - offsetZ + 1.0D - inset;
        double y0 = y - offsetY;
        double y1 = y0 + height;

        tessellator.setBrightness(world.getLightBrightnessForSkyBlocks(x, y + 1, z, 0));
        tessellator.setColorOpaque_F(1.0F, 1.0F, 1.0F);

        // Top
        tessellator.addVertexWithUV(x0, y1, z0, minU, minV);
        tessellator.addVertexWithUV(x0, y1, z1, minU, maxV);
        tessellator.addVertexWithUV(x1, y1, z1, maxU, maxV);
        tessellator.addVertexWithUV(x1, y1, z0, maxU, minV);

        tessellator.setBrightness(world.getLightBrightnessForSkyBlocks(x, y, z, 0));

        // North and south
        if (isSideVisible(world, x, y, z - 1)) {
            tessellator.addVertexWithUV(x0, y1, z0, minU, minV);
            tessellator.addVertexWithUV(x1, y1, z0, maxU, minV);
            tessellator.addVertexWithUV(x1, y0, z0, maxU, maxV);
            tessellator.addVertexWithUV(x0, y0, z0, minU, maxV);
        }
        if (isSideVisible(world, x, y, z + 1)) {
            tessellator.addVertexWithUV(x1, y1, z1, minU, minV);
            tessellator.addVertexWithUV(x0, y1, z1, maxU, minV);
            tessellator.addVertexWithUV(x0, y0, z1, maxU, maxV);
            tessellator.addVertexWithUV(x1, y0, z1, minU, maxV);
        }

        // West and east
        if (isSideVisible(world, x - 1, y, z)) {
            tessellator.addVertexWithUV(x0, y1, z1, minU, minV);
            tessellator.addVertexWithUV(x0, y1, z0, maxU, minV);
            tessellator.addVertexWithUV(x0, y0, z0, maxU, maxV);
            tessellator.addVertexWithUV(x0, y0, z1, minU, maxV);
        }
        if (isSideVisible(world, x + 1, y, z)) {
            tessellator.addVertexWithUV(x1, y1, z0, minU, minV);
            tessellator.addVertexWithUV(x1, y1, z1, maxU, minV);
            tessellator.addVertexWithUV(x1, y0, z1, maxU, maxV);
            tessellator.addVertexWithUV(x1, y0, z0, minU, maxV);
        }
    }

    private boolean isSideVisible(World world, int x, int y, int z) {
        if (!world.blockExists(x, y, z)) {
            return false;
        }
        return !world.getBlock(x, y, z)
            .isOpaqueCube();
    }
}
