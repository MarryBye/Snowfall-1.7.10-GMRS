package com.marrybye.snowfall.compat.configui;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

import net.minecraft.client.gui.GuiScreen;

import com.marrybye.snowfall.Snowfall;
import com.marrybye.snowfall.client.SnowGuiRect;

/**
 * Soft bridge for Config UI screens. Their components are not GuiButtons, so the vanilla detection cannot see them.
 * Everything is read reflectively: Snowfall does not link against Config UI internals, and a changed Config UI only
 * disables this bridge instead of crashing the game.
 */
public final class ConfigUiSnowBridge {

    private static final String SCREEN_CLASS = "com.marrybye.configui.client.GuiConfigScreen";
    private static final Map<GuiScreen, ScreenAccess> SCREENS = new WeakHashMap<GuiScreen, ScreenAccess>();
    private static final Map<String, Field> PUBLIC_FIELDS = new HashMap<String, Field>();
    private static final Map<Class<?>, Method> CONTROL_METHODS = new WeakHashMap<Class<?>, Method>();
    private static boolean failed;

    private ConfigUiSnowBridge() {}

    public static void collect(GuiScreen screen, List<SnowGuiRect> out) {
        if (failed || !SCREEN_CLASS.equals(
            screen.getClass()
                .getName())) {
            return;
        }
        ScreenAccess access = SCREENS.get(screen);
        if (access == null) {
            access = ScreenAccess.create(screen.getClass());
            if (access == null) {
                failed = true;
                return;
            }
            SCREENS.put(screen, access);
        }
        access.collect(screen, out);
    }

    private static Field publicField(Object target, String name) {
        if (target == null) {
            return null;
        }
        String key = target.getClass()
            .getName() + "#"
            + name;
        if (PUBLIC_FIELDS.containsKey(key)) {
            return PUBLIC_FIELDS.get(key);
        }
        Field field = null;
        try {
            field = target.getClass()
                .getField(name);
        } catch (Throwable ignored) {
            // Missing field: cache a null and keep the bridge quiet.
        }
        PUBLIC_FIELDS.put(key, field);
        return field;
    }

    private static boolean isVisible(Object component) {
        if (component == null) {
            return false;
        }
        Field field = publicField(component, "visible");
        if (field == null) {
            return true;
        }
        try {
            return field.getBoolean(component);
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static int intField(Object target, String name) {
        Field field = publicField(target, name);
        if (field == null) {
            return 0;
        }
        try {
            return field.getInt(target);
        } catch (Throwable ignored) {
            return 0;
        }
    }

    private static void addComponent(List<SnowGuiRect> out, Object component) {
        if (!isVisible(component)) {
            return;
        }
        int x = intField(component, "x");
        int y = intField(component, "y");
        int width = intField(component, "width");
        int height = intField(component, "height");
        if (width > 0 && height > 0) {
            out.add(new SnowGuiRect(x, y, width, height, false));
        }
    }

    private static final class ScreenAccess {

        private final Field leftPanel;
        private final Field rightPanel;
        private final Field resetButton;
        private final Field applyButton;
        private final Field closeButton;
        private final Field modal;
        private final Field rows;
        private final Field optionList;

        private final Field modalWidth;
        private final Field modalHeight;
        private final Field modalStayButton;
        private final Field modalLeaveButton;

        private ScreenAccess(Class<?> screen, Class<?> modalType) throws NoSuchFieldException {
            leftPanel = privateField(screen, "leftPanel");
            rightPanel = privateField(screen, "rightPanel");
            resetButton = privateField(screen, "resetButton");
            applyButton = privateField(screen, "applyButton");
            closeButton = privateField(screen, "closeButton");
            modal = privateField(screen, "modal");
            rows = privateField(screen, "rows");
            optionList = privateField(screen, "optionList");

            modalWidth = privateField(modalType, "panelWidth");
            modalHeight = privateField(modalType, "panelHeight");
            modalStayButton = privateField(modalType, "stayButton");
            modalLeaveButton = privateField(modalType, "leaveButton");
        }

        static ScreenAccess create(Class<?> screen) {
            try {
                Class<?> modalType = Class.forName("com.marrybye.configui.ui.UiModal");
                return new ScreenAccess(screen, modalType);
            } catch (Throwable throwable) {
                Snowfall.LOG.warn("Snowfall: Config UI snow bridge is unavailable.", throwable);
                return null;
            }
        }

        private static Field privateField(Class<?> type, String name) throws NoSuchFieldException {
            Field field = type.getDeclaredField(name);
            field.setAccessible(true);
            return field;
        }

        void collect(GuiScreen screen, List<SnowGuiRect> out) {
            Object modalObject = get(modal, screen);
            if (isVisible(modalObject)) {
                int panelWidth = intPrivate(modalWidth, modalObject);
                int panelHeight = intPrivate(modalHeight, modalObject);
                int panelX = (screen.width - panelWidth) / 2;
                int panelY = (screen.height - panelHeight) / 2;
                if (panelWidth > 0 && panelHeight > 0) {
                    out.add(new SnowGuiRect(panelX, panelY, panelWidth, panelHeight, false));
                }
                addComponent(out, get(modalStayButton, modalObject));
                addComponent(out, get(modalLeaveButton, modalObject));
                return;
            }

            addComponent(out, get(leftPanel, screen));
            addComponent(out, get(rightPanel, screen));
            addComponent(out, get(resetButton, screen));
            addComponent(out, get(applyButton, screen));
            addComponent(out, get(closeButton, screen));

            Object optionListObject = get(optionList, screen);
            Object rowsObject = get(rows, screen);
            if (optionListObject == null || !(rowsObject instanceof List)) {
                return;
            }
            int listY = intField(optionListObject, "y");
            int listHeight = intField(optionListObject, "height");
            for (Object row : (List<?>) rowsObject) {
                Object control = control(row);
                if (control == null) {
                    continue;
                }
                String controlClass = control.getClass()
                    .getName();
                if (controlClass.endsWith(".UiTextField") || controlClass.endsWith(".UiNumberField")) {
                    // The GuiTextField mixin already caps the inner text box.
                    continue;
                }
                int controlY = intField(control, "y");
                int controlHeight = intField(control, "height");
                if (controlY + controlHeight <= listY || controlY >= listY + listHeight) {
                    continue;
                }
                addComponent(out, control);
            }
        }

        private static Object get(Field field, Object target) {
            try {
                return field.get(target);
            } catch (Throwable ignored) {
                return null;
            }
        }

        private static int intPrivate(Field field, Object target) {
            try {
                return field.getInt(target);
            } catch (Throwable ignored) {
                return 0;
            }
        }

        private static Object control(Object row) {
            if (row == null) {
                return null;
            }
            Method method = CONTROL_METHODS.get(row.getClass());
            if (method == null) {
                try {
                    method = row.getClass()
                        .getMethod("getControl");
                    CONTROL_METHODS.put(row.getClass(), method);
                } catch (Throwable ignored) {
                    return null;
                }
            }
            try {
                return method.invoke(row);
            } catch (Throwable ignored) {
                return null;
            }
        }
    }
}
