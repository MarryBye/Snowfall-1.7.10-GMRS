package com.marrybye.snowfall.client;

/** Implemented by the GuiContainer mixin so the snow overlay can use the real panel bounds. */
public interface IGuiContainerBounds {

    int snowfall$guiLeft();

    int snowfall$guiTop();

    int snowfall$guiWidth();

    int snowfall$guiHeight();

    boolean snowfall$inForegroundLayer();
}
