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
        // Borderless GuiTextFields (such as Config UI's inner inputs, Creative search, Anvil rename, and Chat) draw no
        // frame of their own; their yPosition is the top pixel of the glyphs, so capping them would draw over text.
        if (field.getVisible() && field.getEnableBackgroundDrawing()) {
            SnowGuiElements
                .captureTextField(field.xPosition - 1, field.yPosition - 1, field.width + 2, field.height + 2);
        }
    }
}
