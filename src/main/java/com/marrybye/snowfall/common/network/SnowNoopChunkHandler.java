package com.marrybye.snowfall.common.network;

import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;

/** Server-side placeholder handler; the server only sends these messages. */
public class SnowNoopChunkHandler implements IMessageHandler<SnowChunkMessage, IMessage> {

    @Override
    public IMessage onMessage(SnowChunkMessage message, MessageContext ctx) {
        return null;
    }
}
