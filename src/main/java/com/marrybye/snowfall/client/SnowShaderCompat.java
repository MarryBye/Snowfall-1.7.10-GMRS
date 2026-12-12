package com.marrybye.snowfall.client;

import net.minecraft.client.renderer.Tessellator;
import net.minecraft.init.Blocks;

import com.gtnewhorizons.angelica.rendering.BlockMaterialAttribute;
import com.gtnewhorizons.angelica.rendering.StateAwareTessellator;

/**
 * Keeps the fake snow out of the shader wind. Celeritas records a block material id for every terrain vertex from the
 * block that is currently being rendered, so snow baked over a plant would inherit the plant's foliage id and sway.
 * The tessellator exposes a per-vertex override; set it to the snow layer material for the duration of our draw.
 */
public final class SnowShaderCompat {

    private static short snowMaterialId = -2;

    private SnowShaderCompat() {}

    private static short snowMaterialId() {
        if (snowMaterialId == -2) {
            try {
                int id = BlockMaterialAttribute.blockMaterialId(Blocks.snow_layer, 0);
                if (id < 0) {
                    id = BlockMaterialAttribute.blockMaterialId(Blocks.snow, 0);
                }
                if (id >= 0) {
                    snowMaterialId = (short) id;
                }
            } catch (Throwable ignored) {
                snowMaterialId = -1;
            }
        }
        return snowMaterialId == -2 ? -1 : snowMaterialId;
    }

    /** Returns the previous override which must be passed to {@link #end(short)}. */
    public static short begin() {
        Tessellator tessellator = Tessellator.instance;
        if (!(tessellator instanceof StateAwareTessellator)) {
            return -1;
        }
        StateAwareTessellator state = (StateAwareTessellator) tessellator;
        short previous = state.angelica$getShaderOverrideBlockId();
        short snow = snowMaterialId();
        if (snow >= 0) {
            state.angelica$setShaderOverrideBlockId(snow);
        }
        return previous;
    }

    public static void end(short previous) {
        Tessellator tessellator = Tessellator.instance;
        if (tessellator instanceof StateAwareTessellator) {
            ((StateAwareTessellator) tessellator).angelica$setShaderOverrideBlockId(previous);
        }
    }

    /** Immediate-mode draws (the world overlay) use the current entity attribute instead of the Celeritas override. */
    public static void beginOverlay() {
        try {
            BlockMaterialAttribute.set(Blocks.snow_layer, 0);
        } catch (Throwable ignored) {}
    }

    public static void endOverlay() {
        try {
            BlockMaterialAttribute.reset();
        } catch (Throwable ignored) {}
    }
}
