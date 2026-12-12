package com.marrybye.snowfall.common.network;

import net.minecraft.entity.player.EntityPlayerMP;

import com.marrybye.snowfall.common.handler.SnowInteractionHandler;

import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;

/**
 * Client -> server action for snowlogging. The client cancels its own right-click so the vanilla action (placing a
 * snow layer, opening a door or an anvil) never runs, then asks the server to perform the snow action.
 */
public class SnowInteractMessage implements IMessage {

    public static final byte SNOWLOG = 0;
    public static final byte SCRAPE = 1;

    private int x;
    private int y;
    private int z;
    private byte action;

    public SnowInteractMessage() {}

    public SnowInteractMessage(int x, int y, int z, byte action) {
        this.x = x;
        this.y = y;
        this.z = z;
        this.action = action;
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        x = buf.readInt();
        y = buf.readShort();
        z = buf.readInt();
        action = buf.readByte();
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeInt(x);
        buf.writeShort(y);
        buf.writeInt(z);
        buf.writeByte(action);
    }

    public static class Handler implements IMessageHandler<SnowInteractMessage, IMessage> {

        @Override
        public IMessage onMessage(SnowInteractMessage message, MessageContext ctx) {
            final EntityPlayerMP player = ctx.getServerHandler().playerEntity;
            if (player != null) {
                final int x = message.x;
                final int y = message.y;
                final int z = message.z;
                final byte action = message.action;
                SnowfallNetwork.schedule(() -> SnowInteractionHandler.handle(player, x, y, z, action));
            }
            return null;
        }
    }
}
