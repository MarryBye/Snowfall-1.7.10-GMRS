package com.marrybye.snowfall.client;

import java.util.List;

import net.minecraft.client.gui.GuiButton;

/** Implemented by the GuiScreen mixin so the snow overlay can see the buttons of any screen. */
public interface IGuiScreenButtons {

    List<GuiButton> snowfall$buttons();
}
