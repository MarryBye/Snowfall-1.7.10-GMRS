package com.marrybye.snowfall.common.network;

import cpw.mods.fml.common.network.simpleimpl.IMessage;
import io.netty.buffer.ByteBuf;

/** One visual snow layer update for a single block position. */
public class SnowLayerMessage implements IMessage {

    private int x;
    private int y;
    private int z;
    private int layers;

    public SnowLayerMessage() {}

    public SnowLayerMessage(int x, int y, int z, int layers) {
        this.x = x;
        this.y = y;
        this.z = z;
        this.layers = layers;
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        x = buf.readInt();
        y = buf.readShort();
        z = buf.readInt();
        layers = buf.readByte() & 255;
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeInt(x);
        buf.writeShort(y);
        buf.writeInt(z);
        buf.writeByte(layers);
    }

    public int getX() {
        return x;
    }

    public int getY() {
        return y;
    }

    public int getZ() {
        return z;
    }

    public int getLayers() {
        return layers;
    }
}
