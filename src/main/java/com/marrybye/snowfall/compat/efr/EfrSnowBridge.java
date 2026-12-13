package com.marrybye.snowfall.compat.efr;

import java.lang.reflect.Method;

import net.minecraft.entity.player.EntityPlayer;

import com.marrybye.snowfall.Snowfall;

import cpw.mods.fml.common.Loader;

/**
 * Soft bridge for Et Futurum Requiem spectator mode. Suppresses hotbar and experience snow caps when the player is
 * spectating and the vanilla hotbar is hidden.
 */
public final class EfrSnowBridge {

    private static final String MOD_ID = "etfuturum";

    private static boolean initialized;
    private static boolean available;
    private static Method isSpectatorMethod;

    private EfrSnowBridge() {}

    public static boolean isSpectator(EntityPlayer player) {
        if (player == null || !Loader.isModLoaded(MOD_ID)) {
            return false;
        }
        if (!initialized) {
            initialize();
        }
        if (!available) {
            return false;
        }
        try {
            return Boolean.TRUE.equals(isSpectatorMethod.invoke(null, player));
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static void initialize() {
        initialized = true;
        try {
            Class<?> spectatorClass = Class.forName("ganymedes01.etfuturum.spectator.SpectatorMode");
            isSpectatorMethod = spectatorClass.getMethod("isSpectator", EntityPlayer.class);
            available = true;
        } catch (Throwable throwable) {
            available = false;
            Snowfall.LOG.warn("Snowfall: Et Futurum Requiem spectator bridge is unavailable.", throwable);
        }
    }
}
