package com.marrybye.snowfall.compat.nei;

import java.lang.reflect.Array;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.inventory.GuiContainer;

import com.marrybye.snowfall.Snowfall;
import com.marrybye.snowfall.client.SnowGuiRect;

import cpw.mods.fml.common.Loader;

/**
 * Soft bridge for NotEnoughItems. NEI widgets are not GuiButtons, so the vanilla detection cannot see them. Their
 * public widget tree is read reflectively, which keeps Snowfall free of a hard NEI dependency and disables the bridge
 * quietly if NEI changes.
 */
public final class NeiSnowBridge {

    private static final String LAYOUT_MANAGER = "codechicken.nei.LayoutManager";
    private static final String WIDGET = "codechicken.nei.Widget";
    private static final String MOD_ID = "NotEnoughItems";

    private static boolean initialized;
    private static boolean available;
    private static Method isNeiHidden;
    private static Class<?> widgetClass;
    private static List<Field> widgetFields;
    private static Method isVisible;
    private static Field xField;
    private static Field yField;
    private static Field widthField;
    private static Field heightField;

    private NeiSnowBridge() {}

    public static void collect(GuiScreen screen, List<SnowGuiRect> out) {
        if (!(screen instanceof GuiContainer) || !Loader.isModLoaded(MOD_ID)) {
            return;
        }
        if (!initialized) {
            initialize();
        }
        if (!available) {
            return;
        }
        if (isNeiHidden != null) {
            try {
                if (Boolean.TRUE.equals(isNeiHidden.invoke(null))) {
                    return;
                }
            } catch (Throwable ignored) {
                // Continue if check fails.
            }
        }

        for (Field field : widgetFields) {
            Object value;
            try {
                value = field.get(null);
            } catch (Throwable ignored) {
                continue;
            }
            if (value == null) {
                continue;
            }
            if (value.getClass()
                .isArray()) {
                int length = Array.getLength(value);
                for (int i = 0; i < length; i++) {
                    addWidget(out, Array.get(value, i));
                }
            } else {
                addWidget(out, value);
            }
        }
    }

    private static void initialize() {
        initialized = true;
        try {
            try {
                Class<?> neiConfig = Class.forName("codechicken.nei.NEIClientConfig");
                isNeiHidden = neiConfig.getMethod("isHidden");
            } catch (Throwable ignored) {
                isNeiHidden = null;
            }
            Class<?> layout = Class.forName(LAYOUT_MANAGER);
            widgetClass = Class.forName(WIDGET);
            isVisible = widgetClass.getMethod("isVisible");
            xField = widgetClass.getField("x");
            yField = widgetClass.getField("y");
            widthField = widgetClass.getField("w");
            heightField = widgetClass.getField("h");

            widgetFields = new ArrayList<Field>();
            for (Field field : layout.getFields()) {
                if (!Modifier.isStatic(field.getModifiers())) {
                    continue;
                }
                Class<?> type = field.getType();
                if (widgetClass.isAssignableFrom(type)
                    || type.isArray() && widgetClass.isAssignableFrom(type.getComponentType())) {
                    widgetFields.add(field);
                }
            }
            available = !widgetFields.isEmpty();
        } catch (Throwable throwable) {
            available = false;
            Snowfall.LOG.warn("Snowfall: NotEnoughItems snow bridge is unavailable.", throwable);
        }
    }

    private static void addWidget(List<SnowGuiRect> out, Object widget) {
        if (widget == null || !widgetClass.isInstance(widget)) {
            return;
        }
        String className = widget.getClass()
            .getName();
        // Labels, zoom previews and borderless item grids have no outer frame for snow to perch on.
        if (className.endsWith(".Label") || className.endsWith(".ItemQuantityField")
            || className.endsWith(".ItemZoom")
            || className.endsWith(".ItemPanel")
            || className.endsWith(".BookmarkPanel")
            || className.endsWith(".PresetsWidget")) {
            return;
        }

        try {
            if (!Boolean.TRUE.equals(isVisible.invoke(widget))) {
                return;
            }
            int x = xField.getInt(widget);
            int y = yField.getInt(widget);
            int width = widthField.getInt(widget);
            int height = heightField.getInt(widget);
            if (width > 0 && height > 0) {
                out.add(new SnowGuiRect(x, y, width, height, false));
            }
        } catch (Throwable ignored) {
            // A single changed widget should not disable the rest of the bridge.
        }
    }
}
