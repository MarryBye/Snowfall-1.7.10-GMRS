package com.marrybye.snowfall.client;

import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraftforge.client.event.GuiScreenEvent.DrawScreenEvent;

import com.marrybye.snowfall.Config;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;

/** Draws the screen snow after the complete screen, including modded drawScreen overrides. */
public class SnowGuiOverlayHandler {

    @SubscribeEvent
    public void onDrawScreenPost(DrawScreenEvent.Post event) {
        GuiScreen screen = event.gui;
        if (screen == null || !Config.enabled) {
            return;
        }
        if (screen instanceof GuiContainer) {
            if (!(screen instanceof IGuiContainerBounds)) {
                return;
            }
            IGuiContainerBounds bounds = (IGuiContainerBounds) screen;
            SnowGuiOverlay.render(
                screen,
                bounds.snowfall$guiLeft(),
                bounds.snowfall$guiTop(),
                bounds.snowfall$guiWidth(),
                bounds.snowfall$guiHeight());
        } else if (Config.guiSnowAllScreens) {
            SnowGuiOverlay.render(screen, 0, 6, screen.width, Math.max(1, screen.height - 6));
        }
    }
}
