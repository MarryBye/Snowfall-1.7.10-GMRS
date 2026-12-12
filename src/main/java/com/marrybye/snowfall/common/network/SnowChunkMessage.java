package com.marrybye.snowfall.common.network;

import cpw.mods.fml.common.network.simpleimpl.IMessage;
import io.netty.buffer.ByteBuf;

/** Full visual snow state for one chunk; sent when a chunk starts or stops being watched. */
public class SnowChunkMessage implements IMessage {

    private int chunkX;
    private int chunkZ;
    private int[] xs;
    private int[] ys;
    private int[] zs;
    private int[] layers;

    public SnowChunkMessage() {}

    public SnowChunkMessage(int chunkX, int chunkZ, int[] xs, int[] ys, int[] zs, int[] layers) {
        this.chunkX = chunkX;
        this.chunkZ = chunkZ;
        this.xs = xs;
        this.ys = ys;
        this.zs = zs;
        this.layers = layers;
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        chunkX = buf.readInt();
        chunkZ = buf.readInt();
        int count = buf.readInt();
        xs = new int[count];
        ys = new int[count];
        zs = new int[count];
        layers = new int[count];
        for (int i = 0; i < count; i++) {
            xs[i] = buf.readInt();
            ys[i] = buf.readShort();
            zs[i] = buf.readInt();
            layers[i] = buf.readByte() & 255;
        }
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeInt(chunkX);
        buf.writeInt(chunkZ);
        int count = xs == null ? 0 : xs.length;
        buf.writeInt(count);
        for (int i = 0; i < count; i++) {
            buf.writeInt(xs[i]);
            buf.writeShort(ys[i]);
            buf.writeInt(zs[i]);
            buf.writeByte(layers[i]);
        }
    }

    public int getChunkX() {
        return chunkX;
    }

    public int getChunkZ() {
        return chunkZ;
    }

    public int[] getXs() {
        return xs;
    }

    public int[] getYs() {
        return ys;
    }

    public int[] getZs() {
        return zs;
    }

    public int[] getLayers() {
        return layers;
    }
}
