package com.marrybye.snowfall.mixins.client;

import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.inventory.GuiContainer;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.marrybye.snowfall.Config;
import com.marrybye.snowfall.client.SnowGuiOverlay;

/** Adds the falling-snow overlay to ordinary screens. */
@Mixin(GuiScreen.class)
public class MixinGuiScreen {

    @Inject(method = "drawScreen", at = @At("TAIL"))
    private void snowfall$drawScreen(int mouseX, int mouseY, float partialTicks, CallbackInfo ci) {
        GuiScreen screen = (GuiScreen) (Object) this;
        if (screen instanceof GuiContainer || !Config.guiSnowAllScreens) {
            return;
        }
        SnowGuiOverlay.render(screen, 0, 6, screen.width, Math.max(1, screen.height - 6));
    }
}
