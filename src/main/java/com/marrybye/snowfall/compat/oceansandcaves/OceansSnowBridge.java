package com.marrybye.snowfall.compat.oceansandcaves;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

import net.minecraft.world.World;

import com.marrybye.snowfall.Snowfall;

import cpw.mods.fml.common.Loader;

/**
 * Soft bridge for Oceans And Caves. A waterlogged fence or slab keeps its water outside the block state, so Snowfall
 * has to ask that mod before it puts snow into the same position.
 */
public final class OceansSnowBridge {

    private static final String MOD_ID = "oceansandcaves";

    private OceansSnowBridge() {}

    /** Always false when Oceans And Caves is not installed. */
    public static boolean isWaterlogged(World world, int x, int y, int z) {
        MethodHandle handle = Holder.IS_WATERLOGGED;
        if (handle == null) {
            return false;
        }
        try {
            return (boolean) handle.invokeExact(world, x, y, z);
        } catch (Throwable ignored) {
            return false;
        }
    }

    /** Resolved on first use, long after all mods have been constructed. */
    private static final class Holder {

        private static final MethodHandle IS_WATERLOGGED = resolve();

        private static MethodHandle resolve() {
            if (!Loader.isModLoaded(MOD_ID)) {
                return null;
            }
            try {
                return MethodHandles.publicLookup()
                    .findStatic(
                        Class.forName("com.marrybye.oceansandcaves.common.fluid.FluidlogManager"),
                        "isWaterlogged",
                        MethodType.methodType(boolean.class, World.class, int.class, int.class, int.class));
            } catch (Throwable throwable) {
                Snowfall.LOG.warn("Snowfall: Oceans And Caves waterlogging bridge is unavailable.", throwable);
                return null;
            }
        }
    }
}
