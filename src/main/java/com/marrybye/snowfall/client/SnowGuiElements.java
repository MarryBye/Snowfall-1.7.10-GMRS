package com.marrybye.snowfall.client;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.inventory.Slot;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.GuiIngameForge;

import com.marrybye.snowfall.Config;
import com.marrybye.snowfall.Snowfall;
import com.marrybye.snowfall.compat.configui.ConfigUiSnowBridge;
import com.marrybye.snowfall.compat.nei.NeiSnowBridge;

/**
 * Draws a generated snow cap along the top edge of every detected UI element. Container panels, every button in
 * {@code GuiScreen.buttonList}, every drawn {@code GuiTextField}, container slots, Config UI components and NEI widgets
 * are found automatically. Screens that draw their own widgets can call
 * {@link #addCoveredRect(int, int, int, int)} while drawing.
 */
public final class SnowGuiElements {

    private static final ResourceLocation CAP_TEXTURE = new ResourceLocation(
        Snowfall.MODID,
        "textures/gui/snow_cap.png");
    private static final int TEXTURE_WIDTH = 32;

    private static final List<SnowGuiRect> CAPTURED = new ArrayList<SnowGuiRect>();
    private static final List<SnowGuiRect> RECTS = new ArrayList<SnowGuiRect>();
    private static final List<SnowGuiRect> SLOT_RECTS = new ArrayList<SnowGuiRect>();
    private static final List<SnowGuiRect> HUD_RECTS = new ArrayList<SnowGuiRect>();
    private static final Set<Long> SEEN = new HashSet<Long>();

    private static final Comparator<SnowGuiRect> PANELS_FIRST = new Comparator<SnowGuiRect>() {

        @Override
        public int compare(SnowGuiRect left, SnowGuiRect right) {
            int area = right.width * right.height - left.width * left.height;
            if (area != 0) {
                return area;
            }
            return left.y - right.y;
        }
    };

    private SnowGuiElements() {}

    /** Clears the rectangles collected by text field and custom screen hooks for the frame that is starting. */
    public static void beginFrame() {
        CAPTURED.clear();
    }

    /**
     * Extension point for screens and mods that draw their own widgets. Call it from drawScreen; the rectangle is
     * used by the overlay pass that runs after the screen has finished drawing.
     */
    public static void addCoveredRect(int x, int y, int width, int height) {
        if (width <= 0 || height <= 0) {
            return;
        }
        CAPTURED.add(new SnowGuiRect(x, y, width, height, false));
    }

    /** Called by the GuiTextField mixin for every text box that was actually drawn this frame. */
    public static void captureTextField(int x, int y, int width, int height) {
        if (width <= 0 || height <= 0) {
            return;
        }
        CAPTURED.add(new SnowGuiRect(x, y, width, height, true));
    }

    public static void render(GuiScreen screen) {
        if (screen == null || !Config.enabled || !Config.guiSnowCover) {
            return;
        }

        RECTS.clear();
        RECTS.addAll(CAPTURED);
        addContainerPanel(screen);
        addButtons(screen);
        ConfigUiSnowBridge.collect(screen, RECTS);
        NeiSnowBridge.collect(screen, RECTS);
        Collections.sort(RECTS, PANELS_FIRST);
        drawRects(screen.width, screen.height, RECTS);
    }

    /**
     * Draws the small snow caps above container slots. Called by the GuiContainer mixin after the panel background and
     * before item stacks, so the caps sit on the slot borders instead of covering the items.
     */
    public static void renderSlotCaps(GuiScreen screen, int guiLeft, int guiTop) {
        if (screen == null || !Config.enabled || !Config.guiSnowCover) {
            return;
        }
        if (!(screen instanceof IGuiContainerSlots)) {
            return;
        }
        List<Slot> slots = ((IGuiContainerSlots) screen).snowfall$slots();
        if (slots == null || slots.isEmpty()) {
            return;
        }

        SLOT_RECTS.clear();
        for (Slot slot : slots) {
            if (slot == null) {
                continue;
            }
            SLOT_RECTS.add(
                new SnowGuiRect(
                    guiLeft + slot.xDisplayPosition - 1,
                    guiTop + slot.yDisplayPosition - 3,
                    18,
                    3,
                    false,
                    3));
        }
        drawRects(screen.width, screen.height, SLOT_RECTS);
    }

    /**
     * Draws the caps on the in-game HUD hotbar. They sit on the slot borders above the item icons, so the items and
     * their counts stay readable. The experience bar cap is drawn separately from inside {@code GuiIngameForge}.
     */
    public static void renderHudCaps(int width, int height) {
        if (!Config.enabled || !Config.guiSnowCover) {
            return;
        }
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.playerController != null && mc.playerController.enableEverythingIsScrewedUpMode()) {
            return;
        }

        HUD_RECTS.clear();
        if (GuiIngameForge.renderHotbar) {
            int hotbarLeft = width / 2 - 91;
            int hotbarTop = height - 22;
            for (int slot = 0; slot < 9; slot++) {
                HUD_RECTS.add(new SnowGuiRect(hotbarLeft + slot * 20, hotbarTop, 20, 3, false, 3));
            }
        }
        drawRects(width, height, HUD_RECTS);
    }

    /**
     * Draws the experience bar cap from inside {@code GuiIngameForge.renderExperience}, after the bar fill and before
     * the level number, so the number stays on top of the snow.
     */
    public static void renderExperienceCap(int width, int height) {
        if (!Config.enabled || !Config.guiSnowCover) {
            return;
        }
        HUD_RECTS.clear();
        HUD_RECTS.add(new SnowGuiRect(width / 2 - 91, height - 29, 182, 2, false, 2));
        drawRects(width, height, HUD_RECTS);
    }

    private static void addContainerPanel(GuiScreen screen) {
        if (!(screen instanceof IGuiContainerBounds)) {
            return;
        }
        IGuiContainerBounds bounds = (IGuiContainerBounds) screen;
        RECTS.add(
            new SnowGuiRect(
                bounds.snowfall$guiLeft(),
                bounds.snowfall$guiTop(),
                bounds.snowfall$guiWidth(),
                bounds.snowfall$guiHeight(),
                false));
    }

    private static void addButtons(GuiScreen screen) {
        if (!(screen instanceof IGuiScreenButtons)) {
            return;
        }
        List<GuiButton> buttons = ((IGuiScreenButtons) screen).snowfall$buttons();
        if (buttons == null) {
            return;
        }
        for (GuiButton button : buttons) {
            if (button == null || !button.visible || button.width <= 0 || button.height <= 0) {
                continue;
            }
            RECTS.add(new SnowGuiRect(button.xPosition, button.yPosition, button.width, button.height, false));
        }
    }

    private static void drawRects(int screenWidth, int screenHeight, List<SnowGuiRect> rects) {
        if (rects.isEmpty()) {
            return;
        }
        SEEN.clear();

        GuiRenderState state = GuiRenderState.capture();
        try {
            GuiRenderState.beginGui2d(true);
            Minecraft.getMinecraft()
                .getTextureManager()
                .bindTexture(CAP_TEXTURE);
            Tessellator tessellator = Tessellator.instance;
            tessellator.startDrawingQuads();
            tessellator.setColorRGBA_F(1.0F, 1.0F, 1.0F, 1.0F);
            for (SnowGuiRect rect : rects) {
                drawCap(tessellator, screenWidth, screenHeight, rect);
            }
            tessellator.draw();
        } finally {
            state.restore();
        }
    }

    private static void drawCap(Tessellator tessellator, int screenWidth, int screenHeight, SnowGuiRect rect) {
        if (!SEEN.add(rect.key())) {
            return;
        }

        int x0 = Math.max(0, rect.x);
        int x1 = Math.min(screenWidth, rect.x + rect.width);
        if (x1 <= x0) {
            return;
        }

        int capHeight = rect.capHeight > 0 ? rect.capHeight
            : rect.textField ? 2 : Math.max(2, Math.min(6, 2 + rect.height / 8));
        capHeight = Math.min(capHeight, rect.height);
        int y0 = Math.max(0, rect.y);
        int y1 = Math.min(screenHeight, rect.y + capHeight);
        if (y1 <= y0) {
            return;
        }

        float uOffset = Math.abs(rect.x * 5 + rect.y * 3) % TEXTURE_WIDTH;
        float u0 = (uOffset + (x0 - rect.x)) / TEXTURE_WIDTH;
        float u1 = (uOffset + (x1 - rect.x)) / TEXTURE_WIDTH;
        float v0 = (y0 - rect.y) / (float) capHeight;
        float v1 = (y1 - rect.y) / (float) capHeight;

        tessellator.addVertexWithUV(x0, y1, 0.0D, u0, v1);
        tessellator.addVertexWithUV(x1, y1, 0.0D, u1, v1);
        tessellator.addVertexWithUV(x1, y0, 0.0D, u1, v0);
        tessellator.addVertexWithUV(x0, y0, 0.0D, u0, v0);
    }
}
