package com.marrybye.snowfall.client;

import java.util.Iterator;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import com.marrybye.snowfall.common.world.SnowLogging;

/**
 * Positions whose fake snow has already been baked into a chunk mesh. The per-frame overlay only draws positions that
 * are not baked yet, so snow is visible immediately and switches to the correctly lit terrain geometry as soon as the
 * chunk is rebuilt.
 */
public final class SnowBakedData {

    private static final Set<Long> BAKED = ConcurrentHashMap.newKeySet();

    private SnowBakedData() {}

    public static void mark(int x, int y, int z) {
        BAKED.add(SnowLogging.key(x, y, z));
    }

    public static boolean isBaked(int x, int y, int z) {
        return BAKED.contains(SnowLogging.key(x, y, z));
    }

    public static void invalidate(int x, int y, int z) {
        BAKED.remove(SnowLogging.key(x, y, z));
    }

    public static void clearChunk(int chunkX, int chunkZ) {
        Iterator<Long> iterator = BAKED.iterator();
        while (iterator.hasNext()) {
            long key = iterator.next();
            if ((SnowLogging.xFromKey(key) >> 4) == chunkX && (SnowLogging.zFromKey(key) >> 4) == chunkZ) {
                iterator.remove();
            }
        }
    }

    public static void clear() {
        BAKED.clear();
    }
}
