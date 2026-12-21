package com.marrybye.snowfall.common.network;

import cpw.mods.fml.common.network.simpleimpl.IMessage;
import io.netty.buffer.ByteBuf;

/**
 * Full visual snow state for one chunk; sent when a chunk starts or stops being watched. Each entry is a short
 * local position ((lx << 12) | (lz << 8) | y) plus one byte of layer count, three bytes per block.
 */
public class SnowChunkMessage implements IMessage {

    private int chunkX;
    private int chunkZ;
    private short[] positions;
    private byte[] layers;

    public SnowChunkMessage() {}

    public SnowChunkMessage(int chunkX, int chunkZ, short[] positions, byte[] layers) {
        this.chunkX = chunkX;
        this.chunkZ = chunkZ;
        this.positions = positions;
        this.layers = layers;
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        chunkX = buf.readInt();
        chunkZ = buf.readInt();
        int count = Math.max(0, Math.min(buf.readInt(), 65536));
        positions = new short[count];
        layers = new byte[count];
        for (int i = 0; i < count; i++) {
            positions[i] = buf.readShort();
            layers[i] = buf.readByte();
        }
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeInt(chunkX);
        buf.writeInt(chunkZ);
        int count = positions == null ? 0 : positions.length;
        buf.writeInt(count);
        for (int i = 0; i < count; i++) {
            buf.writeShort(positions[i]);
            buf.writeByte(layers[i]);
        }
    }

    public int getChunkX() {
        return chunkX;
    }

    public int getChunkZ() {
        return chunkZ;
    }

    public short[] getPositions() {
        return positions;
    }

    public byte[] getLayers() {
        return layers;
    }
}
