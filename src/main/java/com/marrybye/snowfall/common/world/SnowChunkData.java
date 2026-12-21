package com.marrybye.snowfall.common.world;

import java.util.HashSet;
import java.util.Set;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.world.WorldSavedData;

/**
 * Legacy per-world marker of chunks already covered by absolute winter. New worlds store the flag in each chunk's own
 * NBT tag through {@link SnowChunkStorage}; this class is only read once to migrate old worlds.
 */
public class SnowChunkData extends WorldSavedData {

    public static final String ID = "snowfall_chunks";

    private final Set<Long> covered = new HashSet<Long>();

    public SnowChunkData() {
        super(ID);
    }

    public SnowChunkData(String name) {
        super(name);
    }

    /** Returns and removes the legacy covered flag for one chunk. */
    public boolean takeCovered(int chunkX, int chunkZ) {
        boolean removed = covered.remove(Long.valueOf(key(chunkX, chunkZ)));
        if (removed) {
            markDirty();
        }
        return removed;
    }

    private static long key(int chunkX, int chunkZ) {
        return (long) chunkX << 32 ^ (chunkZ & 0xFFFFFFFFL);
    }

    @Override
    public void readFromNBT(NBTTagCompound tag) {
        covered.clear();
        NBTTagList chunks = tag.getTagList("chunks", 10);
        for (int i = 0; i < chunks.tagCount(); i++) {
            NBTTagCompound chunk = chunks.getCompoundTagAt(i);
            covered.add(Long.valueOf(key(chunk.getInteger("x"), chunk.getInteger("z"))));
        }
    }

    @Override
    public void writeToNBT(NBTTagCompound tag) {
        NBTTagList chunks = new NBTTagList();
        for (Long key : covered) {
            NBTTagCompound chunk = new NBTTagCompound();
            chunk.setInteger("x", (int) (key.longValue() >> 32));
            chunk.setInteger("z", (int) key.longValue());
            chunks.appendTag(chunk);
        }
        tag.setTag("chunks", chunks);
    }
}
