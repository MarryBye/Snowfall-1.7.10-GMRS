package com.marrybye.snowfall.client.network;

import net.minecraft.client.Minecraft;
import net.minecraft.world.World;

import com.marrybye.snowfall.client.SnowBakedData;
import com.marrybye.snowfall.common.network.SnowChunkMessage;
import com.marrybye.snowfall.common.world.SnowClientData;

import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;

public class SnowChunkClientHandler implements IMessageHandler<SnowChunkMessage, IMessage> {

    @Override
    public IMessage onMessage(SnowChunkMessage message, MessageContext ctx) {
        if (ctx.side.isClient()) {
            final int chunkX = message.getChunkX();
            final int chunkZ = message.getChunkZ();
            final int[] xs = message.getXs();
            final int[] ys = message.getYs();
            final int[] zs = message.getZs();
            final int[] layers = message.getLayers();
            Minecraft.getMinecraft()
                .func_152344_a(() -> {
                    SnowClientData.clearChunk(chunkX, chunkZ);
                    SnowBakedData.clearChunk(chunkX, chunkZ);
                    if (xs != null) {
                        for (int i = 0; i < xs.length; i++) {
                            SnowClientData.set(xs[i], ys[i], zs[i], layers[i]);
                        }
                    }
                    World world = Minecraft.getMinecraft().theWorld;
                    if (world != null) {
                        // Refresh the newly watched chunk so snowy grass sides appear immediately.
                        world.markBlockRangeForRenderUpdate(
                            chunkX << 4,
                            0,
                            chunkZ << 4,
                            (chunkX << 4) + 15,
                            255,
                            (chunkZ << 4) + 15);
                    }
                });
        }
        return null;
    }
}
