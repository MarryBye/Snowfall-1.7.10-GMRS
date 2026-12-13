package com.marrybye.snowfall.client.network;

import net.minecraft.client.Minecraft;
import net.minecraft.world.World;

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
                    if (xs != null && xs.length > 0) {
                        int minY = 255;
                        int maxY = 0;
                        for (int i = 0; i < xs.length; i++) {
                            SnowClientData.set(xs[i], ys[i], zs[i], layers[i]);
                            if (ys[i] < minY) minY = ys[i];
                            if (ys[i] > maxY) maxY = ys[i];
                        }
                        World world = Minecraft.getMinecraft().theWorld;
                        if (world != null) {
                            world.markBlockRangeForRenderUpdate(
                                chunkX << 4,
                                Math.max(0, minY - 1),
                                chunkZ << 4,
                                (chunkX << 4) + 15,
                                Math.min(255, maxY + 1),
                                (chunkZ << 4) + 15);
                        }
                    }
                });
        }
        return null;
    }
}
