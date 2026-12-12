package com.marrybye.snowfall.mixins.client;

import net.minecraftforge.client.GuiIngameForge;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.marrybye.snowfall.client.SnowGuiElements;

/** Draws the experience bar snow cap before the level number, so the number stays readable. */
@Mixin(GuiIngameForge.class)
public class MixinGuiIngameForge {

    @Inject(
        method = "renderExperience",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/profiler/Profiler;endSection()V",
            ordinal = 0,
            shift = At.Shift.AFTER))
    private void snowfall$drawExperienceCap(int width, int height, CallbackInfo ci) {
        SnowGuiElements.renderExperienceCap(width, height);
    }
}
