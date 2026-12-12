package com.marrybye.snowfall.mixins.client;

import net.minecraft.client.gui.GuiTextField;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.marrybye.snowfall.client.SnowGuiElements;

/** Registers every text box that was drawn so it receives a snow cap in the overlay pass. */
@Mixin(GuiTextField.class)
public class MixinGuiTextField {

    @Inject(method = "drawTextBox", at = @At("RETURN"))
    private void snowfall$captureTextField(CallbackInfo ci) {
        GuiTextField field = (GuiTextField) (Object) this;
        if (field.getVisible()) {
            SnowGuiElements.captureTextField(field.xPosition, field.yPosition, field.width, field.height);
        }
    }
}
