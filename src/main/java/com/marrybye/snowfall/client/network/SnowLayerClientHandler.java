package com.marrybye.snowfall.client.network;

import net.minecraft.client.Minecraft;
import net.minecraft.world.World;

import com.marrybye.snowfall.client.SnowBakedData;
import com.marrybye.snowfall.client.SnowClientData;
import com.marrybye.snowfall.common.network.SnowLayerMessage;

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
                    int previous = SnowClientData.get(x, y, z);
                    SnowClientData.set(x, y, z, layers);
                    SnowBakedData.invalidate(x, y, z);
                    World world = Minecraft.getMinecraft().theWorld;
                    if (world != null) {
                        if (previous != layers) {
                            // Culling of neighbouring snow faces changes with the layer height.
                            world.markBlockRangeForRenderUpdate(x - 1, y - 1, z - 1, x + 1, y + 1, z + 1);
                        } else {
                            // The grass below uses the snowed side texture while a fake layer sits on top of it, and
                            // the upper half of a double plant or door belongs to the same snowlogged column.
                            world.markBlockRangeForRenderUpdate(x, y - 1, z, x, y + 1, z);
                        }
                    }
                });
        }
        return null;
    }
}
