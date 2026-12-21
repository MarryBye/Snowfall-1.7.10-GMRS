package com.marrybye.snowfall.common.network;

import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;

/** Server-side placeholder handler; the server only sends this message. */
public class SnowNoopConfigHandler implements IMessageHandler<SnowConfigSyncMessage, IMessage> {

    @Override
    public IMessage onMessage(SnowConfigSyncMessage message, MessageContext ctx) {
        return null;
    }
}
