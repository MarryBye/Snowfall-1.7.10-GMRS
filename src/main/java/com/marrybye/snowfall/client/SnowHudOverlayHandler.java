package com.marrybye.snowfall.client;

import net.minecraft.client.gui.ScaledResolution;
import net.minecraftforge.client.event.RenderGameOverlayEvent;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;

/** Draws the snow caps on the in-game HUD hotbar and optional HUD overlays. */
public class SnowHudOverlayHandler {

    @SubscribeEvent
    public void onRenderOverlay(RenderGameOverlayEvent.Post event) {
        ScaledResolution resolution = event.resolution;
        if (event.type == RenderGameOverlayEvent.ElementType.HOTBAR) {
            SnowGuiElements.renderHotbarCaps(resolution.getScaledWidth(), resolution.getScaledHeight());
        } else if (event.type == RenderGameOverlayEvent.ElementType.ALL) {
            SnowGuiElements.renderHudOverlayCaps(resolution.getScaledWidth(), resolution.getScaledHeight());
        }
    }
}
