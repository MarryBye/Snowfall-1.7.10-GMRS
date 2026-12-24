package com.marrybye.snowfall.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityClientPlayerMP;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.event.RenderGameOverlayEvent;

import org.lwjgl.opengl.GL11;

import com.marrybye.snowfall.Config;
import com.marrybye.snowfall.Snowfall;
import com.marrybye.snowfall.common.block.BlockPowderSnow;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;

/** Frost creeps over the edges of the screen while the player freezes in powder snow, as in modern Minecraft. */
public class FrostOverlayHandler {

    private static final ResourceLocation TEXTURE = new ResourceLocation(
        Snowfall.MODID,
        "textures/misc/powder_snow_outline.png");
    /** Ticks until the frost is complete; it melts twice as fast. */
    private static final int FULL_FROST_TICKS = 140;

    private EntityClientPlayerMP lastPlayer;
    private int frostTicks;

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft minecraft = Minecraft.getMinecraft();
        EntityClientPlayerMP player = minecraft.thePlayer;
        if (player != lastPlayer) {
            lastPlayer = player;
            frostTicks = 0;
        }
        if (player == null || minecraft.isGamePaused()) {
            return;
        }
        if (Config.powderSnowFreezing && BlockPowderSnow.isFreezing(player)) {
            frostTicks = Math.min(FULL_FROST_TICKS, frostTicks + 1);
        } else {
            frostTicks = Math.max(0, frostTicks - 2);
        }
    }

    @SubscribeEvent
    public void onRenderOverlay(RenderGameOverlayEvent.Post event) {
        if (event.type != RenderGameOverlayEvent.ElementType.HELMET || frostTicks == 0
            || !Config.powderSnowFrostOverlay) {
            return;
        }
        int width = event.resolution.getScaledWidth();
        int height = event.resolution.getScaledHeight();
        GL11.glDisable(GL11.GL_DEPTH_TEST);
        GL11.glDepthMask(false);
        GL11.glEnable(GL11.GL_BLEND);
        OpenGlHelper.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
        GL11.glDisable(GL11.GL_ALPHA_TEST);
        GL11.glColor4f(1.0F, 1.0F, 1.0F, (float) frostTicks / FULL_FROST_TICKS);
        Minecraft.getMinecraft()
            .getTextureManager()
            .bindTexture(TEXTURE);
        Tessellator tessellator = Tessellator.instance;
        tessellator.startDrawingQuads();
        tessellator.addVertexWithUV(0.0D, height, -90.0D, 0.0D, 1.0D);
        tessellator.addVertexWithUV(width, height, -90.0D, 1.0D, 1.0D);
        tessellator.addVertexWithUV(width, 0.0D, -90.0D, 1.0D, 0.0D);
        tessellator.addVertexWithUV(0.0D, 0.0D, -90.0D, 0.0D, 0.0D);
        tessellator.draw();
        GL11.glDepthMask(true);
        GL11.glEnable(GL11.GL_DEPTH_TEST);
        GL11.glEnable(GL11.GL_ALPHA_TEST);
        GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
    }
}
