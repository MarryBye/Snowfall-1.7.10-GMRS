package com.marrybye.snowfall.mixins.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.EntityRenderer;
import net.minecraft.world.World;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.marrybye.snowfall.Config;
import com.marrybye.snowfall.common.world.SnowSupport;

/** Suppresses rain splash particles during absolute winter; snow is drawn by the weather renderer instead. */
@Mixin(EntityRenderer.class)
public class MixinEntityRenderer {

    @Inject(method = "addRainParticles", at = @At("HEAD"), cancellable = true)
    private void snowfall$addRainParticles(CallbackInfo ci) {
        if (Config.enabled && Config.absoluteWinter) {
            World world = Minecraft.getMinecraft().theWorld;
            if (world != null && SnowSupport.isAbsoluteWinter(world)) {
                ci.cancel();
            }
        }
    }
}
