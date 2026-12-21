package com.marrybye.snowfall.common.world;

import java.util.HashMap;
import java.util.Map;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.world.WorldSavedData;

/**
 * Legacy per-world saved snow map from older Snowfall versions. New worlds store the data in each chunk's own NBT tag
 * through {@link SnowChunkStorage}; this class is only read once to migrate old chunks and is never written by the
 * current storage code.
 */
public class SnowLoggingData extends WorldSavedData {

    public static final String ID = "snowfall_snowlogging";

    private final Map<Long, Map<Long, Integer>> byChunk = new HashMap<Long, Map<Long, Integer>>();

    public SnowLoggingData() {
        super(ID);
    }

    public SnowLoggingData(String id) {
        super(id);
    }

    /** Removes and returns all legacy entries for one chunk so the chunk's NBT copy can take over. */
    public Map<Long, Integer> takeChunkEntries(int chunkX, int chunkZ) {
        Map<Long, Integer> chunk = byChunk.remove(Long.valueOf(SnowLogging.chunkKey(chunkX, chunkZ)));
        if (chunk != null) {
            markDirty();
        }
        return chunk;
    }

    @Override
    public void readFromNBT(NBTTagCompound tag) {
        byChunk.clear();
        NBTTagList list = tag.getTagList("layers", 10);
        for (int i = 0; i < list.tagCount(); i++) {
            NBTTagCompound entry = list.getCompoundTagAt(i);
            int x = entry.getInteger("x");
            int y = entry.getInteger("y");
            int z = entry.getInteger("z");
            int count = entry.getByte("layers") & 255;
            if (count > 0) {
                long cKey = SnowLogging.chunkKey(x >> 4, z >> 4);
                Map<Long, Integer> chunk = byChunk.get(Long.valueOf(cKey));
                if (chunk == null) {
                    chunk = new HashMap<Long, Integer>();
                    byChunk.put(Long.valueOf(cKey), chunk);
                }
                chunk.put(Long.valueOf(SnowLogging.key(x, y, z)), Integer.valueOf(count));
            }
        }
    }

    @Override
    public void writeToNBT(NBTTagCompound tag) {
        NBTTagList list = new NBTTagList();
        for (Map<Long, Integer> chunk : byChunk.values()) {
            for (Map.Entry<Long, Integer> entry : chunk.entrySet()) {
                NBTTagCompound item = new NBTTagCompound();
                long key = entry.getKey()
                    .longValue();
                item.setInteger("x", SnowLogging.xFromKey(key));
                item.setInteger("y", SnowLogging.yFromKey(key));
                item.setInteger("z", SnowLogging.zFromKey(key));
                item.setByte(
                    "layers",
                    (byte) entry.getValue()
                        .intValue());
                list.appendTag(item);
            }
        }
        tag.setTag("layers", list);
    }
}
