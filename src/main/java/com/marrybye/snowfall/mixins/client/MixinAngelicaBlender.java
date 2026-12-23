package com.marrybye.snowfall.mixins.client;

import net.minecraft.world.IBlockAccess;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.marrybye.snowfall.client.SnowClientWorld;
import com.marrybye.snowfall.common.world.SnowSupport;

/**
 * Angelica answers {@code colorMultiplier} of the vanilla leaves from its own biome blend and colours every vertex
 * again later, so the frost tint never reaches oak, jungle, acacia and dark oak leaves. Frosted leaves are left to the
 * ordinary colour path. The method runs on chunk builder threads. Angelica loads the class before the late mixins,
 * therefore this one is an early mixin; without Angelica it has no target.
 */
@Pseudo
@Mixin(targets = "com.gtnewhorizons.angelica.rendering.celeritas.BiomeVertexBlender", remap = false)
public class MixinAngelicaBlender {

    /** The value that lets the block compute its own colour. */
    @Unique
    private static final long NOT_BLENDED = -1L;

    @Inject(method = "smoothColor", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private static void snowfall$keepFrostedLeaves(IBlockAccess world, @Coerce Object type, int x, int y, int z,
        CallbackInfoReturnable<Long> cir) {
        if (!SnowSupport.isLeafBlock(world, x, y, z, world.getBlock(x, y, z))) return;
        // The caller may want the bare colour to add the tint itself, which is no reason to let Angelica colour it.
        boolean suppressed = SnowSupport.isBlockTintSuppressed();
        SnowSupport.setSuppressBlockTint(false);
        try {
            if (SnowSupport.shouldTintLeaves(world, SnowClientWorld.resolve(world), x, y, z)) {
                cir.setReturnValue(NOT_BLENDED);
            }
        } finally {
            SnowSupport.setSuppressBlockTint(suppressed);
        }
    }
}
