package com.marrybye.snowfall.client;

import net.minecraft.client.Minecraft;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/** Resolves the real client world for render-time lookups; chunk meshing passes a ChunkCache instead. */
public final class SnowClientWorld {

    private SnowClientWorld() {}

    public static World resolve(IBlockAccess access) {
        return access instanceof World ? (World) access : Minecraft.getMinecraft().theWorld;
    }
}
