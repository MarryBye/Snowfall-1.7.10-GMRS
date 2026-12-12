package com.marrybye.snowfall.mixins.client;

import java.util.List;

import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

import com.marrybye.snowfall.client.IGuiScreenButtons;

/** Exposes the button list of every screen to the snow cap renderer. */
@Mixin(GuiScreen.class)
public abstract class MixinGuiScreen implements IGuiScreenButtons {

    @Shadow
    protected List<GuiButton> buttonList;

    @Override
    public List<GuiButton> snowfall$buttons() {
        return buttonList;
    }
}
