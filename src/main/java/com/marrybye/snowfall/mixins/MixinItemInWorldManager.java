package com.marrybye.snowfall.mixins;

import net.minecraft.block.material.Material;
import net.minecraft.server.management.ItemInWorldManager;
import net.minecraft.world.World;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.marrybye.snowfall.Config;
import com.marrybye.snowfall.common.world.SnowLogging;

/**
 * Converts a broken snowlogged block's snow into a real snow layer immediately inside {@code removeBlock}, avoiding the
 * 1-tick empty ground gap that occurs when waiting for the next world tick.
 */
@Mixin(ItemInWorldManager.class)
public class MixinItemInWorldManager {

    @Shadow
    public World theWorld;

    @Unique
    private final java.util.ArrayDeque<Integer> snowfall$brokenSnowStack = new java.util.ArrayDeque<Integer>();

    @Inject(method = "removeBlock(IIIZ)Z", at = @At("HEAD"), remap = false)
    private void snowfall$captureBrokenSnow(int x, int y, int z, boolean canHarvest,
        CallbackInfoReturnable<Boolean> cir) {
        int layers = 0;
        if (this.theWorld != null && !this.theWorld.isRemote
            && Config.enabled
            && Config.snowLogging
            && Config.realSnowLogging) {
            layers = SnowLogging.takeLayersSilent(this.theWorld, x, y, z);
        }
        this.snowfall$brokenSnowStack.push(layers);
    }

    @Inject(method = "removeBlock(IIIZ)Z", at = @At("RETURN"), remap = false)
    private void snowfall$restoreBrokenSnow(int x, int y, int z, boolean canHarvest,
        CallbackInfoReturnable<Boolean> cir) {
        int layers = this.snowfall$brokenSnowStack.isEmpty() ? 0 : this.snowfall$brokenSnowStack.pop();
        if (layers <= 0 || this.theWorld == null || this.theWorld.isRemote) {
            return;
        }
        if (cir.getReturnValue() && this.theWorld.getBlock(x, y, z)
            .getMaterial() == Material.air) {
            SnowLogging.placeRealSnow(this.theWorld, x, y, z, layers);
            SnowLogging.sync(this.theWorld, x, y, z);
        } else {
            // Break was cancelled or block stayed; restore the snowlog entry.
            SnowLogging.setLayers(this.theWorld, x, y, z, layers);
        }
    }
}
