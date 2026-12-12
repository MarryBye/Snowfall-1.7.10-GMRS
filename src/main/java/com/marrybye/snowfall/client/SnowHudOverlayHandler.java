package com.marrybye.snowfall.client;

import net.minecraft.client.gui.ScaledResolution;
import net.minecraftforge.client.event.RenderGameOverlayEvent;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;

/** Draws the snow caps on the in-game HUD hotbar and experience bar. */
public class SnowHudOverlayHandler {

    @SubscribeEvent
    public void onRenderOverlay(RenderGameOverlayEvent.Post event) {
        if (event.type != RenderGameOverlayEvent.ElementType.ALL) {
            return;
        }
        ScaledResolution resolution = event.resolution;
        SnowGuiElements.renderHudCaps(resolution.getScaledWidth(), resolution.getScaledHeight());
    }
}
