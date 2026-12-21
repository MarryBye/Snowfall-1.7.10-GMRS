package com.marrybye.snowfall.client;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.inventory.GuiContainerCreative;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.inventory.Slot;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.GuiIngameForge;

import com.marrybye.snowfall.Config;
import com.marrybye.snowfall.Snowfall;
import com.marrybye.snowfall.compat.backhand.BackhandSnowBridge;
import com.marrybye.snowfall.compat.efr.EfrSnowBridge;
import com.marrybye.snowfall.compat.mbui.MbUiSnowBridge;
import com.marrybye.snowfall.compat.nei.NeiSnowBridge;
import com.marrybye.snowfall.compat.xaero.XaeroSnowBridge;

/**
 * Draws a generated snow cap along the top edge of every detected UI element. Container panels, every button in
 * {@code GuiScreen.buttonList}, every drawn {@code GuiTextField}, container slots, MBUI components and NEI widgets
 * are found automatically. Screens that draw their own widgets can call
 * {@link #addCoveredRect(int, int, int, int)} while drawing.
 */
public final class SnowGuiElements {

    private static final ResourceLocation CAP_TEXTURE = new ResourceLocation(
        Snowfall.MODID,
        "textures/gui/snow_cap.png");
    private static final int TEXTURE_WIDTH = 32;

    private static final List<SnowGuiRect> CAPTURED = new ArrayList<SnowGuiRect>();
    private static final List<SnowGuiRect> OCCLUDING = new ArrayList<SnowGuiRect>();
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

    /**
     * Clears the rectangles collected by text field, tooltip and custom screen hooks for the frame that is starting.
     */
    public static void beginFrame() {
        CAPTURED.clear();
        OCCLUDING.clear();
    }

    /**
     * Marks a foreground rectangle (such as a hover tooltip or dragged item stack) that snow caps, flakes and banks
     * must never paint over during the current frame.
     */
    public static void addOccludingRect(int x, int y, int width, int height) {
        if (width <= 0 || height <= 0) {
            return;
        }
        OCCLUDING.add(new SnowGuiRect(x, y, width, height, false));
    }

    public static List<SnowGuiRect> occludingRects() {
        return OCCLUDING;
    }

    public static boolean isRectOccluded(int x, int y, int width, int height) {
        for (int i = 0, n = OCCLUDING.size(); i < n; i++) {
            SnowGuiRect occ = OCCLUDING.get(i);
            if (x + width > occ.x && x < occ.x + occ.width && y + height > occ.y && y < occ.y + occ.height) {
                return true;
            }
        }
        return false;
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

    /** Called by the GuiTextField mixin for every framed text box that was actually drawn this frame. */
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
        if (Config.isScreenBlacklisted(
            screen.getClass()
                .getName())) {
            return;
        }

        RECTS.clear();
        RECTS.addAll(CAPTURED);
        addContainerPanel(screen);
        addButtons(screen);
        MbUiSnowBridge.collect(screen, RECTS);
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
        if (Config.isScreenBlacklisted(
            screen.getClass()
                .getName())) {
            return;
        }
        if (!(screen instanceof IGuiContainerSlots)) {
            return;
        }
        List<Slot> slots = ((IGuiContainerSlots) screen).snowfall$slots();
        if (slots == null || slots.isEmpty()) {
            return;
        }

        int panelLeft = 0;
        int panelTop = 0;
        int panelRight = screen.width;
        int panelBottom = screen.height;
        if (screen instanceof IGuiContainerBounds) {
            IGuiContainerBounds bounds = (IGuiContainerBounds) screen;
            panelLeft = Math.max(0, bounds.snowfall$guiLeft());
            panelTop = Math.max(0, bounds.snowfall$guiTop());
            panelRight = Math.min(screen.width, bounds.snowfall$guiLeft() + bounds.snowfall$guiWidth());
            panelBottom = Math.min(screen.height, bounds.snowfall$guiTop() + bounds.snowfall$guiHeight());
        }
        SLOT_RECTS.clear();
        for (Slot slot : slots) {
            if (slot == null || !slot.func_111238_b()) {
                continue;
            }
            int capX = guiLeft + slot.xDisplayPosition - 1;
            int capY = guiTop + slot.yDisplayPosition - 3;
            if (capX < panelLeft || capY < panelTop || capX + 18 > panelRight || capY + 3 > panelBottom) {
                continue;
            }
            SLOT_RECTS.add(new SnowGuiRect(capX, capY, 18, 3, false, 3));
        }
        drawRects(screen.width, screen.height, SLOT_RECTS);
    }

    /**
     * Draws the caps on the in-game HUD hotbar (including Backhand's offhand slot when visible). Called from
     * {@code RenderGameOverlayEvent.Post(HOTBAR)} so the caps never appear when a mod (such as Et Futurum Requiem's
     * spectator mode) cancels or hides the hotbar.
     */
    public static void renderHotbarCaps(int width, int height) {
        if (!Config.enabled || !Config.guiHudSnowCover) {
            return;
        }
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.gameSettings.hideGUI
            || (mc.playerController != null && mc.playerController.enableEverythingIsScrewedUpMode())
            || EfrSnowBridge.isSpectator(mc.thePlayer)) {
            return;
        }

        HUD_RECTS.clear();
        if (GuiIngameForge.renderHotbar) {
            int hotbarLeft = width / 2 - 91;
            int hotbarTop = height - 22;
            for (int slot = 0; slot < 9; slot++) {
                HUD_RECTS.add(new SnowGuiRect(hotbarLeft + slot * 20, hotbarTop, 20, 3, false, 3));
            }
            BackhandSnowBridge.collectHotbar(width, height, HUD_RECTS);
        }
        drawRects(width, height, HUD_RECTS);
    }

    /** Draws HUD snow caps for optional overlays such as Xaero's Minimap. */
    public static void renderHudOverlayCaps(int width, int height) {
        if (!Config.enabled || !Config.guiHudSnowCover) {
            return;
        }
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.gameSettings.hideGUI) {
            return;
        }
        HUD_RECTS.clear();
        XaeroSnowBridge.collectHud(width, height, HUD_RECTS);
        drawRects(width, height, HUD_RECTS);
    }

    /**
     * Draws the experience bar cap from inside {@code GuiIngameForge.renderExperience}, after the bar fill and before
     * the level number, so the number stays on top of the snow.
     */
    public static void renderExperienceCap(int width, int height) {
        if (!Config.enabled || !Config.guiHudSnowCover) {
            return;
        }
        Minecraft mc = Minecraft.getMinecraft();
        if (EfrSnowBridge.isSpectator(mc.thePlayer)) {
            return;
        }
        HUD_RECTS.clear();
        HUD_RECTS.add(new SnowGuiRect(width / 2 - 91, height - 29, 182, 2, false, 2));
        drawRects(width, height, HUD_RECTS);
    }

    private static Field creativeTabPageField;
    private static boolean creativeTabPageResolved;

    private static int getCreativeTabPage(GuiContainerCreative screen) {
        if (!creativeTabPageResolved) {
            creativeTabPageResolved = true;
            try {
                creativeTabPageField = GuiContainerCreative.class.getDeclaredField("tabPage");
                creativeTabPageField.setAccessible(true);
            } catch (Throwable ignored) {
                creativeTabPageField = null;
            }
        }
        if (creativeTabPageField != null) {
            try {
                return creativeTabPageField.getInt(screen);
            } catch (Throwable ignored) {
                return 0;
            }
        }
        return 0;
    }

    private static void addContainerPanel(GuiScreen screen) {
        if (!(screen instanceof IGuiContainerBounds)) {
            return;
        }
        IGuiContainerBounds bounds = (IGuiContainerBounds) screen;
        int guiLeft = bounds.snowfall$guiLeft();
        int guiTop = bounds.snowfall$guiTop();
        int guiWidth = bounds.snowfall$guiWidth();
        int guiHeight = bounds.snowfall$guiHeight();

        if (screen instanceof GuiContainerCreative) {
            GuiContainerCreative creative = (GuiContainerCreative) screen;
            int selectedIndex = creative.func_147056_g();
            int tabPage = getCreativeTabPage(creative);
            int start = tabPage * 10;
            int end = Math.min(CreativeTabs.creativeTabArray.length, (tabPage + 1) * 10 + 2);
            if (tabPage != 0) {
                start += 2;
            }

            int selectedTopTabX = -1;
            for (int i = 0; i < CreativeTabs.creativeTabArray.length; i++) {
                CreativeTabs tab = CreativeTabs.creativeTabArray[i];
                if (tab == null || !tab.isTabInFirstRow()) {
                    continue;
                }
                boolean visible = tab == CreativeTabs.tabAllSearch || tab == CreativeTabs.tabInventory
                    || (i >= start && i < end && tab.getTabPage() == tabPage);
                if (!visible) {
                    continue;
                }
                int col = tab.getTabColumn();
                int tabX = col * 28;
                if (col == 5) {
                    tabX = guiWidth - 28;
                } else if (col > 0) {
                    tabX += col;
                }
                int drawX = guiLeft + tabX;
                int drawY = guiTop - 28;
                // The creative tab sprite has a rounded, transparent top; inset the cap so it sits on the tab body
                // instead of floating above the icon row.
                RECTS.add(new SnowGuiRect(drawX + 2, drawY + 3, 24, 28, false, 3));
                if (tab.getTabIndex() == selectedIndex) {
                    selectedTopTabX = drawX;
                }
            }

            // Avoid drawing the main panel cap across the open seam of the selected top-row tab.
            if (selectedTopTabX >= guiLeft) {
                int leftW = selectedTopTabX - guiLeft;
                if (leftW > 0) {
                    RECTS.add(new SnowGuiRect(guiLeft, guiTop, leftW, guiHeight, false));
                }
                int rightX = selectedTopTabX + 28;
                int rightW = (guiLeft + guiWidth) - rightX;
                if (rightW > 0) {
                    RECTS.add(new SnowGuiRect(rightX, guiTop, rightW, guiHeight, false));
                }
                return;
            }
        }

        RECTS.add(new SnowGuiRect(guiLeft, guiTop, guiWidth, guiHeight, false));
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

        GuiRenderState.push();
        try {
            GuiRenderState.beginGui2d(true);
            Minecraft.getMinecraft()
                .getTextureManager()
                .bindTexture(CAP_TEXTURE);
            Tessellator tessellator = Tessellator.instance;
            tessellator.startDrawingQuads();
            tessellator.setColorRGBA_F(1.0F, 1.0F, 1.0F, 1.0F);
            for (int i = 0, n = rects.size(); i < n; i++) {
                drawCap(tessellator, screenWidth, screenHeight, rects, rects.get(i));
            }
            tessellator.draw();
        } finally {
            GuiRenderState.pop();
        }
    }

    private static void drawCap(Tessellator tessellator, int screenWidth, int screenHeight, List<SnowGuiRect> allRects,
        SnowGuiRect rect) {
        if (!SEEN.add(rect.key())) {
            return;
        }

        int x0 = Math.max(0, rect.x);
        int x1 = Math.min(screenWidth, rect.x + rect.width);
        if (x1 <= x0) {
            return;
        }

        int capY;
        int capHeight;
        if (rect.capHeight > 0) {
            capY = rect.y;
            capHeight = Math.min(rect.capHeight, rect.height);
        } else if (rect.textField) {
            capY = rect.y;
            capHeight = Math.min(2, rect.height);
        } else if (rect.height < 12) {
            return;
        } else if (rect.height >= 48) {
            // Panels and container windows: perch on the top border so inner padding and container titles stay clear.
            capHeight = 4;
            capY = rect.y - 2;
        } else if (rect.height >= 18) {
            // Standard 20px buttons, toggles and input fields: sit on the border/bevel above icons, knobs and text.
            capHeight = 3;
            capY = rect.y - 1;
        } else {
            // Compact 12..17px buttons: 2px cap strictly on the top border.
            capHeight = 2;
            capY = rect.y - 1;
        }

        int y0 = Math.max(0, capY);
        int y1 = Math.min(screenHeight, capY + capHeight);
        if (y1 <= y0) {
            return;
        }

        boolean checkShelter = rect.capHeight == 0;
        emitClippedSpan(
            tessellator,
            rect,
            capY,
            capHeight,
            x0,
            x1,
            y0,
            y1,
            allRects,
            checkShelter ? 0 : allRects.size(),
            0);
    }

    private static void emitClippedSpan(Tessellator tessellator, SnowGuiRect rect, int capY, int capHeight, int sx0,
        int sx1, int y0, int y1, List<SnowGuiRect> allRects, int shelterIdx, int occIdx) {
        if (sx1 <= sx0) {
            return;
        }

        for (int i = shelterIdx, n = allRects.size(); i < n; i++) {
            SnowGuiRect other = allRects.get(i);
            if (other == rect || other.capHeight > 0) {
                continue;
            }
            // Skip spans where another element sits flush directly above this top border (<= 2px gap), e.g. stacked
            // trade or state buttons. Do not treat an enclosing parent panel as a flush roof.
            int otherBottom = other.y + other.height;
            if (otherBottom >= rect.y - 2 && otherBottom <= rect.y + 2) {
                int ox0 = other.x;
                int ox1 = other.x + other.width;
                if (ox1 > sx0 && ox0 < sx1) {
                    if (ox0 > sx0) {
                        emitClippedSpan(tessellator, rect, capY, capHeight, sx0, ox0, y0, y1, allRects, i + 1, occIdx);
                    }
                    if (ox1 < sx1) {
                        emitClippedSpan(tessellator, rect, capY, capHeight, ox1, sx1, y0, y1, allRects, i + 1, occIdx);
                    }
                    return;
                }
            }
        }

        for (int i = occIdx, n = OCCLUDING.size(); i < n; i++) {
            SnowGuiRect occ = OCCLUDING.get(i);
            if (y1 <= occ.y || y0 >= occ.y + occ.height) {
                continue;
            }
            int ox0 = occ.x;
            int ox1 = occ.x + occ.width;
            if (ox1 > sx0 && ox0 < sx1) {
                if (ox0 > sx0) {
                    emitClippedSpan(
                        tessellator,
                        rect,
                        capY,
                        capHeight,
                        sx0,
                        ox0,
                        y0,
                        y1,
                        allRects,
                        allRects.size(),
                        i + 1);
                }
                if (ox1 < sx1) {
                    emitClippedSpan(
                        tessellator,
                        rect,
                        capY,
                        capHeight,
                        ox1,
                        sx1,
                        y0,
                        y1,
                        allRects,
                        allRects.size(),
                        i + 1);
                }
                return;
            }
        }

        float uOffset = Math.abs(rect.x * 5 + rect.y * 3) % TEXTURE_WIDTH;
        float u0 = (uOffset + (sx0 - rect.x)) / TEXTURE_WIDTH;
        float u1 = (uOffset + (sx1 - rect.x)) / TEXTURE_WIDTH;
        float v0 = (y0 - capY) / (float) capHeight;
        float v1 = (y1 - capY) / (float) capHeight;

        tessellator.addVertexWithUV(sx0, y1, 0.0D, u0, v1);
        tessellator.addVertexWithUV(sx1, y1, 0.0D, u1, v1);
        tessellator.addVertexWithUV(sx1, y0, 0.0D, u1, v0);
        tessellator.addVertexWithUV(sx0, y0, 0.0D, u0, v0);
    }
}
