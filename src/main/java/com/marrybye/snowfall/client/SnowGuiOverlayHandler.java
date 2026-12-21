package com.marrybye.snowfall.client;

import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraftforge.client.event.GuiScreenEvent.DrawScreenEvent;
import net.minecraftforge.client.event.GuiScreenEvent.InitGuiEvent;

import com.marrybye.snowfall.Config;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;

/**
 * Draws the element snow caps and the falling snow after the complete screen, including modded drawScreen overrides.
 * Snow accumulates at the bottom of the whole screen and starts over whenever a screen is opened.
 */
public class SnowGuiOverlayHandler {

    @SubscribeEvent
    public void onInitGui(InitGuiEvent.Post event) {
        SnowGuiOverlay.reset();
    }

    @SubscribeEvent
    public void onDrawScreenPre(DrawScreenEvent.Pre event) {
        SnowGuiElements.beginFrame();
    }

    @SubscribeEvent
    public void onDrawScreenPost(DrawScreenEvent.Post event) {
        GuiScreen screen = event.gui;
        if (screen == null || !Config.enabled) {
            return;
        }
        if (Config.isScreenBlacklisted(
            screen.getClass()
                .getName())) {
            return;
        }
        if (!(screen instanceof GuiContainer) && !Config.guiSnowAllScreens) {
            return;
        }
        SnowGuiElements.render(screen);
        SnowGuiOverlay.render(screen, 0, 0, screen.width, screen.height);
    }
}
