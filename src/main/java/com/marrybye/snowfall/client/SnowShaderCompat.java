package com.marrybye.snowfall.client;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Method;

import net.minecraft.block.Block;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.init.Blocks;

/**
 * Keeps the fake snow out of the shader wind when Angelica/Celeritas is installed. The compatibility hook is
 * reflective so Angelica remains optional and never becomes a hard dependency. Resolution is performed once during
 * class initialization; the immutable holder is safe to read from Celeritas chunk worker threads and the cached method
 * handles avoid reflective argument boxing.
 */
public final class SnowShaderCompat {

    public static final short NO_OVERRIDE = Short.MIN_VALUE;

    private static final Hook HOOK = Hook.create();

    private static final MethodHandle SHADER_PACK_IN_USE = findShaderPackCheck();

    private SnowShaderCompat() {}

    /** True while Angelica renders with a shader pack. Such packs ignore the fog of the game. */
    public static boolean isShaderPackInUse() {
        if (SHADER_PACK_IN_USE == null) {
            return false;
        }
        try {
            return (boolean) SHADER_PACK_IN_USE.invokeExact();
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static MethodHandle findShaderPackCheck() {
        try {
            Class<?> api = Class
                .forName("net.irisshaders.iris.api.v0.IrisApi", false, SnowShaderCompat.class.getClassLoader());
            Object instance = api.getMethod("getInstance")
                .invoke(null);
            return MethodHandles.lookup()
                .unreflect(api.getMethod("isShaderPackInUse"))
                .bindTo(instance);
        } catch (Throwable ignored) {
            return null;
        }
    }

    /** Returns the previous override which must be passed to {@link #end(short)}. */
    public static short begin() {
        Hook hook = HOOK;
        if (!hook.available) {
            return NO_OVERRIDE;
        }
        Tessellator tessellator = Tessellator.instance;
        if (!hook.stateAwareClass.isInstance(tessellator)) {
            return NO_OVERRIDE;
        }
        try {
            short snow = hook.snowMaterialId;
            if (snow < 0) {
                return NO_OVERRIDE;
            }
            short previous = (short) hook.getOverride.invokeExact((Object) tessellator);
            hook.setOverride.invokeExact((Object) tessellator, snow);
            return previous;
        } catch (Throwable ignored) {
            return NO_OVERRIDE;
        }
    }

    public static void end(short previous) {
        if (previous == NO_OVERRIDE) {
            return;
        }
        Hook hook = HOOK;
        if (!hook.available) {
            return;
        }
        Tessellator tessellator = Tessellator.instance;
        if (hook.stateAwareClass.isInstance(tessellator)) {
            try {
                hook.setOverride.invokeExact((Object) tessellator, previous);
            } catch (Throwable ignored) {
                // Keep rendering intact if Angelica changes its hook.
            }
        }
    }

    /** Immediate-mode draws (the world overlay) use the current entity attribute instead of the Celeritas override. */
    public static void beginOverlay() {
        Hook hook = HOOK;
        if (!hook.available) {
            return;
        }
        try {
            hook.setMaterial.invokeExact((Block) Blocks.snow_layer, 0);
        } catch (Throwable ignored) {
            // Optional renderer hook.
        }
    }

    public static void endOverlay() {
        Hook hook = HOOK;
        if (!hook.available) {
            return;
        }
        try {
            hook.resetMaterial.invokeExact();
        } catch (Throwable ignored) {
            // Optional renderer hook.
        }
    }

    /** Immutable, safely published Angelica hook. */
    private static final class Hook {

        private final boolean available;
        private final Class<?> stateAwareClass;
        private final MethodHandle getOverride;
        private final MethodHandle setOverride;
        private final MethodHandle setMaterial;
        private final MethodHandle resetMaterial;
        private final short snowMaterialId;

        private Hook(boolean available, Class<?> stateAwareClass, MethodHandle getOverride, MethodHandle setOverride,
            MethodHandle setMaterial, MethodHandle resetMaterial, short snowMaterialId) {
            this.available = available;
            this.stateAwareClass = stateAwareClass;
            this.getOverride = getOverride;
            this.setOverride = setOverride;
            this.setMaterial = setMaterial;
            this.resetMaterial = resetMaterial;
            this.snowMaterialId = snowMaterialId;
        }

        private static Hook create() {
            try {
                ClassLoader loader = SnowShaderCompat.class.getClassLoader();
                Class<?> attributes = Class
                    .forName("com.gtnewhorizons.angelica.rendering.BlockMaterialAttribute", false, loader);
                Class<?> stateAware = Class
                    .forName("com.gtnewhorizons.angelica.rendering.StateAwareTessellator", false, loader);
                Method getMethod = stateAware.getMethod("angelica$getShaderOverrideBlockId");
                Method setMethod = stateAware.getMethod("angelica$setShaderOverrideBlockId", short.class);
                Method blockMaterialId = attributes.getMethod("blockMaterialId", Block.class, int.class);
                Method setMaterialMethod = attributes.getMethod("set", Block.class, int.class);
                Method resetMethod = attributes.getMethod("reset");
                MethodHandles.Lookup lookup = MethodHandles.lookup();
                MethodHandle getOverride = lookup.unreflect(getMethod)
                    .asType(MethodType.methodType(short.class, Object.class));
                MethodHandle setOverride = lookup.unreflect(setMethod)
                    .asType(MethodType.methodType(void.class, Object.class, short.class));
                MethodHandle blockId = lookup.unreflect(blockMaterialId)
                    .asType(MethodType.methodType(int.class, Block.class, int.class));
                MethodHandle setMaterial = lookup.unreflect(setMaterialMethod)
                    .asType(MethodType.methodType(void.class, Block.class, int.class));
                MethodHandle reset = lookup.unreflect(resetMethod)
                    .asType(MethodType.methodType(void.class));
                short snowId = -1;
                try {
                    int id = (int) blockId.invokeExact((Block) Blocks.snow_layer, 0);
                    if (id < 0) {
                        id = (int) blockId.invokeExact((Block) Blocks.snow, 0);
                    }
                    if (id >= 0) {
                        snowId = (short) id;
                    }
                } catch (Throwable ignored) {
                    snowId = -1;
                }
                return new Hook(true, stateAware, getOverride, setOverride, setMaterial, reset, snowId);
            } catch (Throwable ignored) {
                return new Hook(false, null, null, null, null, null, (short) -1);
            }
        }
    }
}
