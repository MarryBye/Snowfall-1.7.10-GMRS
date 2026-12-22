package com.marrybye.snowfall.client.network;

import net.minecraft.client.Minecraft;

import com.marrybye.snowfall.Config;
import com.marrybye.snowfall.Snowfall;
import com.marrybye.snowfall.common.network.SnowConfigSyncMessage;

import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;

/** Applies the gameplay configuration sent by the server on the client thread. */
public class SnowConfigSyncClientHandler implements IMessageHandler<SnowConfigSyncMessage, IMessage> {

    @Override
    public IMessage onMessage(final SnowConfigSyncMessage message, MessageContext ctx) {
        if (!ctx.side.isClient() || message == null) {
            return null;
        }
        final Config.Snapshot incoming = message.getSnapshot();
        Minecraft.getMinecraft()
            .func_152344_a(() -> {
                if (Minecraft.getMinecraft()
                    .isIntegratedServerRunning()) {
                    // The host shares these fields with its own server.
                    return;
                }
                boolean beforeWinter = Config.absoluteWinter;
                boolean beforeEnabled = Config.enabled;
                boolean beforeLogging = Config.snowLogging;
                boolean beforeReal = Config.realSnowLogging;
                boolean beforeLeaves = Config.snowyLeaves;
                boolean beforePlants = Config.snowyPlants;
                Config.applyServerSync(incoming);
                boolean visualChanged = beforeWinter != Config.absoluteWinter || beforeEnabled != Config.enabled
                    || beforeLogging != Config.snowLogging
                    || beforeReal != Config.realSnowLogging
                    || beforeLeaves != Config.snowyLeaves
                    || beforePlants != Config.snowyPlants;
                Minecraft mc = Minecraft.getMinecraft();
                if (visualChanged && mc.renderGlobal != null) {
                    mc.renderGlobal.loadRenderers();
                }
                Snowfall.debug(
                    "Applied server configuration snapshot: absoluteWinter=" + Config.absoluteWinter
                        + ", snowLogging="
                        + Config.snowLogging
                        + ", realSnowLogging="
                        + Config.realSnowLogging
                        + ".");
            });
        return null;
    }
}
