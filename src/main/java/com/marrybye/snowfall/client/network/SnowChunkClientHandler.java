package com.marrybye.snowfall.client.network;

import net.minecraft.client.Minecraft;
import net.minecraft.world.World;

import com.marrybye.snowfall.client.SnowClientData;
import com.marrybye.snowfall.common.network.SnowChunkMessage;

import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;

public class SnowChunkClientHandler implements IMessageHandler<SnowChunkMessage, IMessage> {

    @Override
    public IMessage onMessage(SnowChunkMessage message, MessageContext ctx) {
        if (ctx.side.isClient()) {
            final int chunkX = message.getChunkX();
            final int chunkZ = message.getChunkZ();
            final short[] positions = message.getPositions();
            final byte[] layers = message.getLayers();
            Minecraft.getMinecraft()
                .func_152344_a(() -> {
                    SnowClientData.clearChunk(chunkX, chunkZ);
                    if (positions != null && positions.length > 0) {
                        int minY = 255;
                        int maxY = 0;
                        for (int i = 0; i < positions.length; i++) {
                            int pos = positions[i] & 0xFFFF;
                            int localX = pos >>> 12 & 15;
                            int localZ = pos >>> 8 & 15;
                            int y = pos & 255;
                            int x = (chunkX << 4) + localX;
                            int z = (chunkZ << 4) + localZ;
                            int layer = layers == null ? 0 : layers[i] & 255;
                            SnowClientData.set(x, y, z, layer);
                            if (y < minY) {
                                minY = y;
                            }
                            if (y > maxY) {
                                maxY = y;
                            }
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
