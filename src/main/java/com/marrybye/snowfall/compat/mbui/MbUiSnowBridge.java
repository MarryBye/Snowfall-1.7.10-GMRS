package com.marrybye.snowfall.compat.mbui;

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
 * Soft bridge for MBUI screens. Their components are not GuiButtons, so the vanilla detection cannot see them.
 * Everything is read reflectively: Snowfall does not link against MBUI internals, and a changed MBUI only
 * disables this bridge instead of crashing the game.
 */
public final class MbUiSnowBridge {

    private static final String SCREEN_CLASS = "com.marrybye.mbui.client.MbConfigScreen";
    private static final Map<GuiScreen, ScreenAccess> SCREENS = new WeakHashMap<GuiScreen, ScreenAccess>();
    private static final Map<String, Field> PUBLIC_FIELDS = new HashMap<String, Field>();
    private static final Map<Class<?>, Method> CONTROL_METHODS = new WeakHashMap<Class<?>, Method>();
    private static boolean failed;

    private MbUiSnowBridge() {}

    public static void collect(GuiScreen screen, List<SnowGuiRect> out) {
        if (failed || screen == null) {
            return;
        }
        Class<?> baseClass = findMbConfigScreenClass(screen.getClass());
        if (baseClass == null) {
            return;
        }
        ScreenAccess access = SCREENS.get(screen);
        if (access == null) {
            access = ScreenAccess.create(baseClass);
            if (access == null) {
                failed = true;
                return;
            }
            SCREENS.put(screen, access);
        }
        access.collect(screen, out);
    }

    /** Walks the superclass chain so every subclass of MbConfigScreen is recognized. */
    private static Class<?> findMbConfigScreenClass(Class<?> type) {
        Class<?> current = type;
        while (current != null) {
            if (SCREEN_CLASS.equals(current.getName())) {
                return current;
            }
            current = current.getSuperclass();
        }
        return null;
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
                Class<?> modalType = Class.forName("com.marrybye.mbui.ui.UiModal");
                return new ScreenAccess(screen, modalType);
            } catch (Throwable throwable) {
                Snowfall.LOG.warn("Snowfall: MBUI snow bridge is unavailable.", throwable);
                return null;
            }
        }

        private static Field privateField(Class<?> type, String name) throws NoSuchFieldException {
            Class<?> current = type;
            while (current != null) {
                try {
                    Field field = current.getDeclaredField(name);
                    field.setAccessible(true);
                    return field;
                } catch (NoSuchFieldException ignored) {
                    current = current.getSuperclass();
                }
            }
            throw new NoSuchFieldException(name);
        }

        void collect(GuiScreen screen, List<SnowGuiRect> out) {
            Object modalObject = get(modal, screen);
            if (isVisible(modalObject)) {
                // Clear any background screen caps captured before the modal overlay was drawn.
                out.clear();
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
                int controlY = intField(control, "y");
                int controlHeight = intField(control, "height");
                // Only cap controls whose top border is actually inside the scroll list's scissor region.
                if (controlY < listY + 2 || controlY + 4 > listY + listHeight || controlHeight <= 0) {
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
