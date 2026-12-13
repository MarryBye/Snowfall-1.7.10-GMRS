package com.marrybye.snowfall.client;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import com.marrybye.snowfall.common.world.SnowLogging;

/**
 * Tracks which snowlogged positions are already baked into a chunk mesh versus still awaiting a chunk rebuild, indexed
 * by chunk for O(1) chunk cleanup. The per-frame overlay only iterates {@link #unbakedEntries()}, which is empty in
 * steady state.
 */
public final class SnowBakedData {

    private static final Set<Long> BAKED = ConcurrentHashMap.newKeySet();
    private static final Set<Long> UNBAKED = ConcurrentHashMap.newKeySet();
    private static final Map<Long, Set<Long>> BY_CHUNK = new ConcurrentHashMap<Long, Set<Long>>();

    private SnowBakedData() {}

    public static void mark(int x, int y, int z) {
        long key = SnowLogging.key(x, y, z);
        BAKED.add(key);
        UNBAKED.remove(key);
        trackChunk(x, z, key);
    }

    public static void markUnbaked(int x, int y, int z) {
        long key = SnowLogging.key(x, y, z);
        if (!BAKED.contains(key)) {
            UNBAKED.add(key);
            trackChunk(x, z, key);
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
            trackChunk(x, z, key);
        } else {
            UNBAKED.remove(key);
            untrackChunk(x, z, key);
        }
    }

    public static void clearPosition(int x, int y, int z) {
        long key = SnowLogging.key(x, y, z);
        BAKED.remove(key);
        UNBAKED.remove(key);
        untrackChunk(x, z, key);
    }

    public static Set<Long> unbakedEntries() {
        return UNBAKED;
    }

    public static void clearChunk(int chunkX, int chunkZ) {
        Set<Long> keys = BY_CHUNK.remove(SnowLogging.chunkKey(chunkX, chunkZ));
        if (keys == null || keys.isEmpty()) {
            return;
        }
        for (Long key : keys) {
            BAKED.remove(key);
            UNBAKED.remove(key);
        }
    }

    public static void clear() {
        BAKED.clear();
        UNBAKED.clear();
        BY_CHUNK.clear();
    }

    private static void trackChunk(int x, int z, long key) {
        long cKey = SnowLogging.chunkKey(x >> 4, z >> 4);
        Set<Long> set = BY_CHUNK.get(cKey);
        if (set == null) {
            Set<Long> created = ConcurrentHashMap.newKeySet();
            Set<Long> existing = BY_CHUNK.putIfAbsent(cKey, created);
            set = existing != null ? existing : created;
        }
        set.add(key);
    }

    private static void untrackChunk(int x, int z, long key) {
        long cKey = SnowLogging.chunkKey(x >> 4, z >> 4);
        Set<Long> set = BY_CHUNK.get(cKey);
        if (set != null) {
            set.remove(key);
            if (set.isEmpty()) {
                BY_CHUNK.remove(cKey, set);
            }
        }
    }
}
