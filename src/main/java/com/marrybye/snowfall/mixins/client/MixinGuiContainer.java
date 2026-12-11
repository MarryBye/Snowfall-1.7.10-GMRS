package com.marrybye.snowfall.mixins.client;

import net.minecraft.client.gui.inventory.GuiContainer;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

import com.marrybye.snowfall.client.IGuiContainerBounds;

/** Exposes the panel bounds of every container screen to the snow overlay. */
@Mixin(GuiContainer.class)
public class MixinGuiContainer implements IGuiContainerBounds {

    @Shadow
    protected int guiLeft;
    @Shadow
    protected int guiTop;
    @Shadow
    protected int xSize;
    @Shadow
    protected int ySize;

    @Override
    public int snowfall$guiLeft() {
        return guiLeft;
    }

    @Override
    public int snowfall$guiTop() {
        return guiTop;
    }

    @Override
    public int snowfall$guiWidth() {
        return xSize;
    }

    @Override
    public int snowfall$guiHeight() {
        return ySize;
    }
}
