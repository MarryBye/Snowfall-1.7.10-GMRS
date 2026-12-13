package com.marrybye.snowfall.client;

import java.util.Iterator;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import com.marrybye.snowfall.common.world.SnowLogging;

/**
 * Tracks which snowlogged positions are already baked into a chunk mesh versus still awaiting a chunk rebuild. The
 * per-frame overlay only iterates {@link #unbakedEntries()}, which is empty in steady state.
 */
public final class SnowBakedData {

    private static final Set<Long> BAKED = ConcurrentHashMap.newKeySet();
    private static final Set<Long> UNBAKED = ConcurrentHashMap.newKeySet();

    private SnowBakedData() {}

    public static void mark(int x, int y, int z) {
        long key = SnowLogging.key(x, y, z);
        BAKED.add(key);
        UNBAKED.remove(key);
    }

    public static void markUnbaked(int x, int y, int z) {
        long key = SnowLogging.key(x, y, z);
        if (!BAKED.contains(key)) {
            UNBAKED.add(key);
        }
    }

    public static boolean isBaked(int x, int y, int z) {
        return BAKED.contains(SnowLogging.key(x, y, z));
    }

    public static void invalidate(int x, int y, int z) {
        long key = SnowLogging.key(x, y, z);
        BAKED.remove(key);
        if (com.marrybye.snowfall.common.world.SnowClientData.get(x, y, z) > 0) {
            UNBAKED.add(key);
        } else {
            UNBAKED.remove(key);
        }
    }

    public static void clearPosition(int x, int y, int z) {
        long key = SnowLogging.key(x, y, z);
        BAKED.remove(key);
        UNBAKED.remove(key);
    }

    public static Set<Long> unbakedEntries() {
        return UNBAKED;
    }

    public static void clearChunk(int chunkX, int chunkZ) {
        clearChunkFromSet(BAKED, chunkX, chunkZ);
        clearChunkFromSet(UNBAKED, chunkX, chunkZ);
    }

    private static void clearChunkFromSet(Set<Long> set, int chunkX, int chunkZ) {
        Iterator<Long> iterator = set.iterator();
        while (iterator.hasNext()) {
            long key = iterator.next();
            if ((SnowLogging.xFromKey(key) >> 4) == chunkX && (SnowLogging.zFromKey(key) >> 4) == chunkZ) {
                iterator.remove();
            }
        }
    }

    public static void clear() {
        BAKED.clear();
        UNBAKED.clear();
    }
}
