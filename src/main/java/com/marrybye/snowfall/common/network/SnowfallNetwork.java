package com.marrybye.snowfall.common.network;

import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;

import com.marrybye.snowfall.Snowfall;

import cpw.mods.fml.common.network.NetworkRegistry;
import cpw.mods.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import cpw.mods.fml.relauncher.Side;

/**
 * Network channel for the snowlogging interaction. Messages arrive on the netty thread, so their work is queued and
 * executed from the server world tick.
 */
public final class SnowfallNetwork {

    public static final SimpleNetworkWrapper INSTANCE = NetworkRegistry.INSTANCE.newSimpleChannel("snowfall");

    private static final Queue<Runnable> SERVER_TASKS = new ConcurrentLinkedQueue<Runnable>();

    private SnowfallNetwork() {}

    public static void init() {
        INSTANCE.registerMessage(SnowInteractMessage.Handler.class, SnowInteractMessage.class, 0, Side.SERVER);
    }

    public static void schedule(Runnable task) {
        SERVER_TASKS.add(task);
    }

    public static void runScheduledTasks() {
        Runnable task;
        while ((task = SERVER_TASKS.poll()) != null) {
            try {
                task.run();
            } catch (Throwable throwable) {
                Snowfall.LOG.error("Snowfall: failed to run a snowlogging task", throwable);
            }
        }
    }
}
