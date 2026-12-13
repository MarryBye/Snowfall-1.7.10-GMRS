package com.marrybye.snowfall.compat.backhand;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.entity.player.EntityPlayer;

import com.marrybye.snowfall.Snowfall;
import com.marrybye.snowfall.client.SnowGuiRect;

import cpw.mods.fml.common.Loader;

/**
 * Soft bridge for GTNH Backhand. Reads Backhand's offhand hotbar slot visibility and offsets reflectively so Snowfall
 * can draw a matching snow cap without a hard dependency on Backhand.
 */
public final class BackhandSnowBridge {

    private static final String MOD_ID = "backhand";
    private static final String DOUBLE_WIDE_MOD_ID = "doublewidesurprise";

    private static boolean initialized;
    private static boolean available;
    private static Method getOffhandItem;
    private static Field renderWhenEmptyField;
    private static Field xOffsetField;
    private static Field yOffsetField;

    private BackhandSnowBridge() {}

    public static void collectHotbar(int screenWidth, int screenHeight, List<SnowGuiRect> out) {
        if (!Loader.isModLoaded(MOD_ID)) {
            return;
        }
        if (!initialized) {
            initialize();
        }
        if (!available) {
            return;
        }
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.thePlayer == null) {
            return;
        }
        try {
            Object offhandStack = getOffhandItem.invoke(null, mc.thePlayer);
            boolean renderWhenEmpty = renderWhenEmptyField.getBoolean(null);
            if (offhandStack == null && !renderWhenEmpty) {
                return;
            }
            int baseOffset = Loader.isModLoaded(DOUBLE_WIDE_MOD_ID) ? 212 : 125;
            int xOffset = baseOffset - xOffsetField.getInt(null);
            int yOffset = yOffsetField.getInt(null);
            int x = screenWidth / 2 - xOffset;
            int y = screenHeight - 22 - yOffset;
            out.add(new SnowGuiRect(x, y, 22, 22, false, 3));
        } catch (Throwable ignored) {
            // Keep HUD rendering intact if Backhand changes.
        }
    }

    private static void initialize() {
        initialized = true;
        try {
            Class<?> utils = Class.forName("xonin.backhand.api.core.BackhandUtils");
            Class<?> config = Class.forName("xonin.backhand.utils.BackhandConfigClient");
            getOffhandItem = utils.getMethod("getOffhandItem", EntityPlayer.class);
            renderWhenEmptyField = config.getField("RenderOffhandHotbarSlotWhenEmpty");
            xOffsetField = config.getField("offhandHotbarSlotXOffset");
            yOffsetField = config.getField("offhandHotbarSlotYOffset");
            available = true;
        } catch (Throwable throwable) {
            available = false;
            Snowfall.LOG.warn("Snowfall: Backhand snow bridge is unavailable.", throwable);
        }
    }
}
