package com.marrybye.snowfall.client.network;

import net.minecraft.client.Minecraft;
import net.minecraft.world.World;

import com.marrybye.snowfall.client.SnowBakedData;
import com.marrybye.snowfall.common.network.SnowLayerMessage;
import com.marrybye.snowfall.common.world.SnowClientData;

import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;

public class SnowLayerClientHandler implements IMessageHandler<SnowLayerMessage, IMessage> {

    @Override
    public IMessage onMessage(SnowLayerMessage message, MessageContext ctx) {
        if (ctx.side.isClient()) {
            final int x = message.getX();
            final int y = message.getY();
            final int z = message.getZ();
            final int layers = message.getLayers();
            Minecraft.getMinecraft()
                .func_152344_a(() -> {
                    SnowClientData.set(x, y, z, layers);
                    SnowBakedData.invalidate(x, y, z);
                    World world = Minecraft.getMinecraft().theWorld;
                    if (world != null) {
                        // The grass below uses the snowed side texture while a fake layer sits on top of it.
                        world.markBlockRangeForRenderUpdate(x, y - 1, z, x, y, z);
                    }
                });
        }
        return null;
    }
}
