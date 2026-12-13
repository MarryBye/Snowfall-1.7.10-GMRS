package com.marrybye.snowfall.client;

import net.minecraft.block.Block;
import net.minecraft.block.BlockDoor;
import net.minecraft.block.BlockDoublePlant;
import net.minecraft.block.material.Material;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.entity.Entity;
import net.minecraft.init.Blocks;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;
import net.minecraftforge.client.event.RenderWorldLastEvent;

import org.lwjgl.opengl.GL11;

import com.marrybye.snowfall.Config;
import com.marrybye.snowfall.common.world.SnowLogging;
import com.marrybye.snowfall.common.world.SnowSupport;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;

/**
 * Visual mode: draws an automatic snow base under plants, fences, doors, anvils, chests and other supported blocks when
 * all four horizontal neighbours carry snow. Nothing is replaced and nothing is stored. The real snowlogging mode uses
 * {@link SnowOverlayRenderer} instead.
 */
public class SnowBaseRenderer {

    private static final int RADIUS = 12;

    @SubscribeEvent
    public void onRenderWorldLast(RenderWorldLastEvent event) {
        if (!Config.enabled || !Config.snowLogging || Config.realSnowLogging || !Config.visualSnowCover) {
            return;
        }
        Minecraft minecraft = Minecraft.getMinecraft();
        World world = minecraft.theWorld;
        Entity view = minecraft.renderViewEntity;
        if (world == null || view == null) {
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
        minecraft.entityRenderer.enableLightmap(event.partialTicks);
        minecraft.getTextureManager()
            .bindTexture(TextureMap.locationBlocksTexture);

        // RenderBlocks works in absolute world coordinates, so move the world back under the camera first.
        GL11.glTranslated(-offsetX, -offsetY, -offsetZ);

        Tessellator tessellator = Tessellator.instance;
        SnowShaderCompat.beginOverlay();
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
                    if (block.getMaterial() == Material.air || block == Blocks.snow_layer || block == Blocks.snow) {
                        continue;
                    }
                    int meta = world.getBlockMetadata(x, y, z);
                    if ((block instanceof BlockDoor || block instanceof BlockDoublePlant) && (meta & 8) != 0) {
                        // Only the lower half of a door or double plant gets the base.
                        continue;
                    }
                    boolean supported = SnowLogging.canHoldSnow(block, meta);
                    boolean tileEntityBlock = block.hasTileEntity(meta);
                    if (!supported && !tileEntityBlock) {
                        continue;
                    }
                    if (tileEntityBlock && !isLargeBlock(block, world, x, y, z)) {
                        continue;
                    }
                    if (world.getBlock(x, y - 1, z)
                        .getMaterial() == Material.air) {
                        // The supporting block is gone; do not leave a floating base.
                        continue;
                    }
                    if (!SnowSupport.hasSnowAround(world, x, y, z)) {
                        continue;
                    }
                    SnowRenderUtil.render(world, x, y, z, 1);
                }
            }
        }
        tessellator.draw();
        SnowShaderCompat.endOverlay();

        GL11.glTranslated(offsetX, offsetY, offsetZ);
        minecraft.entityRenderer.disableLightmap(event.partialTicks);

        GL11.glPopMatrix();
        GL11.glPopAttrib();
    }

    /** Chests are slightly smaller than a full cube; ignore tiny tile-entity blocks such as hoppers or signs. */
    private boolean isLargeBlock(Block block, World world, int x, int y, int z) {
        AxisAlignedBB box = block.getCollisionBoundingBoxFromPool(world, x, y, z);
        return box != null && box.maxY - box.minY >= 0.75D
            && box.maxX - box.minX >= 0.75D
            && box.maxZ - box.minZ >= 0.75D;
    }
}
