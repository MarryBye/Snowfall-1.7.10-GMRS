package com.marrybye.snowfall.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.entity.Entity;
import net.minecraft.init.Blocks;
import net.minecraft.world.World;
import net.minecraftforge.client.event.RenderWorldLastEvent;

import org.lwjgl.opengl.GL11;

import com.marrybye.snowfall.Config;
import com.marrybye.snowfall.common.world.SnowLogging;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;

/**
 * Real snowlogging mode: draws the visual snow layer stored in {@link SnowClientData} over the untouched original
 * block. The block itself never changes, so fence connections, door logic, chest inventories and anvils keep working.
 */
public class SnowOverlayRenderer {

    private static final double MAX_DISTANCE_SQ = 64.0D * 64.0D;
    private final List<Long> visibleKeys = new ArrayList<Long>();

    @SubscribeEvent
    public void onRenderWorldLast(RenderWorldLastEvent event) {
        if (!Config.enabled || !Config.snowLogging || !Config.realSnowLogging) {
            return;
        }
        Set<Long> unbaked = SnowBakedData.unbakedEntries();
        if (unbaked.isEmpty()) {
            return;
        }
        Minecraft minecraft = Minecraft.getMinecraft();
        World world = minecraft.theWorld;
        Entity view = minecraft.renderViewEntity;
        if (world == null || view == null) {
            return;
        }

        // Check first whether anything actually needs drawing before touching GL state, texture binding and lightmap.
        visibleKeys.clear();
        for (Long keyObj : unbaked) {
            long key = keyObj.longValue();
            int x = SnowLogging.xFromKey(key);
            int y = SnowLogging.yFromKey(key);
            int z = SnowLogging.zFromKey(key);
            int layers = SnowClientData.get(x, y, z);
            if (layers <= 0) {
                continue;
            }
            double dx = x + 0.5D - view.posX;
            double dy = y + 0.5D - view.posY;
            double dz = z + 0.5D - view.posZ;
            if (dx * dx + dy * dy + dz * dz > MAX_DISTANCE_SQ) {
                continue;
            }
            Block block = world.getBlock(x, y, z);
            int meta = world.getBlockMetadata(x, y, z);
            if (block == Blocks.snow_layer || !SnowLogging.canHoldSnow(block, meta)) {
                continue;
            }
            if (SnowBakedData.isBaked(x, y, z)) {
                continue;
            }
            visibleKeys.add(keyObj);
        }
        if (visibleKeys.isEmpty()) {
            return;
        }

        double offsetX = RenderManager.renderPosX;
        double offsetY = RenderManager.renderPosY;
        double offsetZ = RenderManager.renderPosZ;

        GL11.glPushAttrib(GL11.GL_ENABLE_BIT);
        GL11.glPushMatrix();
        GL11.glEnable(GL11.GL_TEXTURE_2D);
        GL11.glDisable(GL11.GL_LIGHTING);
        GL11.glDisable(GL11.GL_CULL_FACE);
        GL11.glDisable(GL11.GL_BLEND);
        // The game turns fog off right before this event but keeps its parameters; the terrain around has fog.
        GL11.glEnable(GL11.GL_FOG);
        minecraft.entityRenderer.enableLightmap(event.partialTicks);
        minecraft.getTextureManager()
            .bindTexture(TextureMap.locationBlocksTexture);

        // RenderBlocks works in absolute world coordinates, so move the world back under the camera first.
        GL11.glTranslated(-offsetX, -offsetY, -offsetZ);

        Tessellator tessellator = Tessellator.instance;
        SnowShaderCompat.beginOverlay();
        tessellator.startDrawingQuads();
        for (int i = 0; i < visibleKeys.size(); i++) {
            long key = visibleKeys.get(i)
                .longValue();
            int x = SnowLogging.xFromKey(key);
            int y = SnowLogging.yFromKey(key);
            int z = SnowLogging.zFromKey(key);
            int layers = SnowClientData.get(x, y, z);
            if (layers > 0) {
                SnowRenderUtil.render(world, x, y, z, layers);
            }
        }
        tessellator.draw();
        SnowShaderCompat.endOverlay();

        GL11.glTranslated(offsetX, offsetY, offsetZ);
        minecraft.entityRenderer.disableLightmap(event.partialTicks);

        GL11.glPopMatrix();
        GL11.glPopAttrib();
    }
}
