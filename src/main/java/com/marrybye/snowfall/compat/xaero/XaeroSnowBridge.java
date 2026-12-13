package com.marrybye.snowfall.compat.xaero;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;

import com.marrybye.snowfall.Snowfall;
import com.marrybye.snowfall.client.SnowGuiRect;

import cpw.mods.fml.common.Loader;

/**
 * Soft bridge for Xaero's Minimap. Reads the minimap HUD position and size reflectively so a snow cap can be drawn
 * along the top edge of the minimap frame when it is visible.
 */
public final class XaeroSnowBridge {

    private static boolean initialized;
    private static boolean available;

    private static Object modInstance;
    private static Method getSettingsMethod;
    private static Method getMinimapEnabledMethod;
    private static Method getMinimapSizeMethod;
    private static Method getMinimapScaleMethod;
    private static Method getMinimapXMethod;
    private static Method getMinimapYMethod;
    private static Field minimapShapeField;
    private static Field minimapXField;
    private static Field minimapYField;
    private static Field minimapFromRightField;
    private static Field minimapFromBottomField;

    private XaeroSnowBridge() {}

    public static void collectHud(int screenWidth, int screenHeight, List<SnowGuiRect> out) {
        if (!Loader.isModLoaded("XaeroMinimap") && !Loader.isModLoaded("xaerominimap")) {
            return;
        }
        if (!initialized) {
            initialize();
        }
        if (!available) {
            return;
        }
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.gameSettings.hideGUI) {
            return;
        }
        try {
            Object settings = getSettingsMethod.invoke(modInstance);
            if (settings == null) {
                return;
            }
            if (getMinimapEnabledMethod != null && !Boolean.TRUE.equals(getMinimapEnabledMethod.invoke(settings))) {
                return;
            }
            // Skip circle minimap shape if shape == 1; a flat rectangular cap looks best on the square frame.
            if (minimapShapeField != null && minimapShapeField.getInt(settings) == 1) {
                return;
            }

            ScaledResolution res = new ScaledResolution(mc, mc.displayWidth, mc.displayHeight);
            int scaleFactor = Math.max(1, res.getScaleFactor());

            int rawSize = getMinimapSizeMethod != null ? ((Number) getMinimapSizeMethod.invoke(settings)).intValue()
                : 128;
            double minimapScale = getMinimapScaleMethod != null
                ? ((Number) getMinimapScaleMethod.invoke(settings)).doubleValue()
                : scaleFactor;
            if (minimapScale <= 0.0D) {
                minimapScale = scaleFactor;
            }

            // Xaero's minimap box includes a 4px border on each side in minimap pixels.
            int boxPixels = (int) Math.round((rawSize + 8) * (minimapScale / scaleFactor));
            if (boxPixels <= 8) {
                return;
            }

            int x;
            int y;
            if (getMinimapXMethod != null && getMinimapYMethod != null) {
                x = ((Number) getMinimapXMethod.invoke(settings)).intValue();
                y = ((Number) getMinimapYMethod.invoke(settings)).intValue();
            } else if (minimapXField != null && minimapYField != null) {
                x = minimapXField.getInt(settings);
                y = minimapYField.getInt(settings);
                boolean fromRight = minimapFromRightField != null && minimapFromRightField.getBoolean(settings);
                boolean fromBottom = minimapFromBottomField != null && minimapFromBottomField.getBoolean(settings);
                if (fromRight) {
                    x = screenWidth - x - boxPixels;
                }
                if (fromBottom) {
                    y = screenHeight - y - boxPixels;
                }
            } else {
                // Standard default: top-right corner with 5px margin.
                x = screenWidth - boxPixels - 5;
                y = 5;
            }

            out.add(new SnowGuiRect(x, y, boxPixels, boxPixels, false, 3));
        } catch (Throwable ignored) {
            // Never disrupt HUD rendering if Xaero's internal API differs.
        }
    }

    private static void initialize() {
        initialized = true;
        try {
            Class<?> modClass = findClass("xaero.minimap.XaeroMinimap", "xaero.common.HudMod");
            if (modClass == null) {
                available = false;
                return;
            }
            Field instanceField = findField(modClass, "instance", "INSTANCE");
            if (instanceField != null) {
                instanceField.setAccessible(true);
                modInstance = instanceField.get(null);
            }
            if (modInstance == null) {
                available = false;
                return;
            }
            getSettingsMethod = modClass.getMethod("getSettings");
            Object settings = getSettingsMethod.invoke(modInstance);
            if (settings == null) {
                available = false;
                return;
            }
            Class<?> settingsClass = settings.getClass();
            getMinimapEnabledMethod = findMethod(settingsClass, "getMinimap");
            getMinimapSizeMethod = findMethod(settingsClass, "getMinimapSize");
            getMinimapScaleMethod = findMethod(settingsClass, "getMinimapScale");
            getMinimapXMethod = findMethod(settingsClass, "getMinimapX");
            getMinimapYMethod = findMethod(settingsClass, "getMinimapY");
            minimapShapeField = findField(settingsClass, "minimapShape");
            minimapXField = findField(settingsClass, "minimapX", "x");
            minimapYField = findField(settingsClass, "minimapY", "y");
            minimapFromRightField = findField(settingsClass, "fromRight");
            minimapFromBottomField = findField(settingsClass, "fromBottom");
            available = true;
        } catch (Throwable throwable) {
            available = false;
            Snowfall.LOG.warn("Snowfall: Xaero's Minimap snow bridge is unavailable.", throwable);
        }
    }

    private static Class<?> findClass(String... names) {
        for (String name : names) {
            try {
                return Class.forName(name);
            } catch (ClassNotFoundException ignored) {
                // Try next candidate.
            }
        }
        return null;
    }

    private static Method findMethod(Class<?> type, String name) {
        try {
            return type.getMethod(name);
        } catch (NoSuchMethodException ignored) {
            return null;
        }
    }

    private static Field findField(Class<?> type, String... names) {
        for (String name : names) {
            try {
                Field field = type.getField(name);
                field.setAccessible(true);
                return field;
            } catch (NoSuchFieldException ignored) {
                try {
                    Field field = type.getDeclaredField(name);
                    field.setAccessible(true);
                    return field;
                } catch (NoSuchFieldException ignoredAgain) {
                    // Try next candidate.
                }
            }
        }
        return null;
    }
}
