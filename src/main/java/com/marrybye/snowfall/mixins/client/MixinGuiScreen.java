package com.marrybye.snowfall.mixins.client;

import java.util.List;

import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.marrybye.snowfall.client.IGuiContainerBounds;
import com.marrybye.snowfall.client.IGuiScreenButtons;
import com.marrybye.snowfall.client.SnowGuiElements;

/** Exposes the button list of every screen and records drawn tooltip bounds so snow overlays never cover hover text. */
@Mixin(GuiScreen.class)
public abstract class MixinGuiScreen implements IGuiScreenButtons {

    @Shadow
    public int width;
    @Shadow
    public int height;
    @Shadow
    protected List<GuiButton> buttonList;

    @Override
    public List<GuiButton> snowfall$buttons() {
        return buttonList;
    }

    @SuppressWarnings("rawtypes")
    @Inject(method = "drawHoveringText", at = @At("HEAD"), remap = false)
    private void snowfall$captureTooltip(List textLines, int x, int y, FontRenderer font, CallbackInfo ci) {
        if (textLines == null || textLines.isEmpty() || font == null) {
            return;
        }
        int maxLineWidth = 0;
        for (Object lineObj : textLines) {
            if (lineObj != null) {
                int w = font.getStringWidth(lineObj.toString());
                if (w > maxLineWidth) {
                    maxLineWidth = w;
                }
            }
        }
        int offsetX = 0;
        int offsetY = 0;
        if ((Object) this instanceof IGuiContainerBounds) {
            IGuiContainerBounds bounds = (IGuiContainerBounds) (Object) this;
            if (bounds.snowfall$inForegroundLayer()) {
                // drawGuiContainerForegroundLayer is rendered under glTranslatef(guiLeft, guiTop, 0).
                offsetX = bounds.snowfall$guiLeft();
                offsetY = bounds.snowfall$guiTop();
            }
        }
        int boxX = x + 12;
        int boxY = y - 12;
        int boxHeight = 8;
        if (textLines.size() > 1) {
            boxHeight += 2 + (textLines.size() - 1) * 10;
        }
        if (boxX + offsetX + maxLineWidth > this.width) {
            boxX -= 28 + maxLineWidth;
        }
        if (boxY + offsetY + boxHeight + 6 > this.height) {
            boxY = this.height - offsetY - boxHeight - 6;
        }
        SnowGuiElements.addOccludingRect(boxX + offsetX - 4, boxY + offsetY - 4, maxLineWidth + 8, boxHeight + 8);
    }
}
