package com.marrybye.snowfall.mixins.client;

import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.inventory.GuiContainer;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.marrybye.snowfall.client.SnowGuiOverlay;

/** Adds the snow overlay after the container contents, including modded container screens. */
@Mixin(GuiContainer.class)
public class MixinGuiContainer {

    @Shadow
    protected int guiLeft;
    @Shadow
    protected int guiTop;
    @Shadow
    protected int xSize;
    @Shadow
    protected int ySize;

    @Inject(method = "drawScreen", at = @At("TAIL"))
    private void snowfall$drawScreen(int mouseX, int mouseY, float partialTicks, CallbackInfo ci) {
        SnowGuiOverlay.render((GuiScreen) (Object) this, guiLeft, guiTop, xSize, ySize);
    }
}
