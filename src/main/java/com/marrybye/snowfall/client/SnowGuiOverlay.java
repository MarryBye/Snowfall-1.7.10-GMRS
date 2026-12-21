package com.marrybye.snowfall.client;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.renderer.Tessellator;

import com.marrybye.snowfall.Config;

/**
 * Falling snow over an open screen. Flakes spawn above the screen, fall across the whole screen and build a slow,
 * chaotic snow bank along the bottom edge. Hills grow from random columns; given enough time the bank can reach a
 * large part of the screen. The simulator is reset whenever another screen is opened, so every menu starts clean.
 */
public final class SnowGuiOverlay {

    private static final int SNOW_SURFACE = 0xFFF7FBFF;
    private static final int SNOW_BODY = 0xFFE6F1FB;
    private static final int SNOW_BODY_LIGHT = 0xFFEFF7FE;
    private static final int SNOW_BODY_DARK = 0xFFD9E8F6;
    private static final int SNOW_EDGE = 0xFFB8D3E9;
    private static final int SNOW_SHADOW = 0xFFC9DFF2;
    private static final int FLAKE_COLOR = 0xF2FFFFFF;

    /** Seconds between two hill growth steps at the reference width. */
    private static final float HILL_INTERVAL = 0.12F;
    private static final int HILL_REFERENCE_WIDTH = 640;

    private static final Random RANDOM = new Random();
    private static final List<Flake> FLAKES = new ArrayList<Flake>();

    private static GuiScreen currentScreen;
    private static int areaLeft;
    private static int areaTop;
    private static int areaWidth;
    private static int areaHeight;
    private static long lastFrame;
    private static int[] accumulation;
    private static float hillTimer;

    private SnowGuiOverlay() {}

    /** Clears the bank and the flakes. Called when a screen is initialized or reopened. */
    public static void reset() {
        currentScreen = null;
        areaWidth = 0;
        areaHeight = 0;
        accumulation = null;
        hillTimer = 0.0F;
        lastFrame = 0L;
        FLAKES.clear();
    }

    public static void render(GuiScreen screen, int left, int top, int width, int height) {
        if (screen == null || width <= 0 || height <= 0) {
            return;
        }
        if (!Config.enabled || (!Config.guiSnowfall && !Config.guiSnowAccumulation)) {
            return;
        }
        if (screen != currentScreen || left != areaLeft
            || top != areaTop
            || width != areaWidth
            || height != areaHeight) {
            resetState(screen, left, top, width, height);
        }

        long now = Minecraft.getSystemTime();
        float delta = lastFrame == 0L ? 0.0F : Math.min(0.1F, Math.max(0.0F, (now - lastFrame) / 1000.0F));
        lastFrame = now;

        update(delta);
        draw();
    }

    private static void resetState(GuiScreen screen, int left, int top, int width, int height) {
        currentScreen = screen;
        areaLeft = left;
        areaTop = top;
        areaWidth = width;
        areaHeight = height;
        accumulation = new int[width];
        hillTimer = 0.0F;
        lastFrame = 0L;
        FLAKES.clear();
        int initialFlakes = Config.guiSnowfall ? desiredCount() / 2 : 0;
        for (int i = 0; i < initialFlakes; i++) {
            FLAKES.add(newFlake(true));
        }
    }

    private static int desiredCount() {
        return Math.max(0, Math.min(240, Config.guiSnowIntensity * 3 / 2));
    }

    private static void update(float delta) {
        int desired = Config.guiSnowfall ? desiredCount() : 0;
        while (FLAKES.size() < desired) {
            FLAKES.add(newFlake(false));
        }
        while (FLAKES.size() > desired) {
            FLAKES.remove(FLAKES.size() - 1);
        }

        if (Config.guiSnowAccumulation) {
            growHills(delta);
        }
        if (!Config.guiSnowfall) {
            return;
        }

        Iterator<Flake> iterator = FLAKES.iterator();
        while (iterator.hasNext()) {
            Flake flake = iterator.next();
            flake.y += flake.vy * delta;
            flake.x += flake.drift * delta;

            if (flake.x < areaLeft) {
                flake.x += areaWidth;
            } else if (flake.x >= areaLeft + areaWidth) {
                flake.x -= areaWidth;
            }

            int column = (int) Math.floor(flake.x - areaLeft);
            if (column < 0 || column >= areaWidth) {
                flake.x = areaLeft + RANDOM.nextFloat() * areaWidth;
                continue;
            }

            int bank = Config.guiSnowAccumulation ? bankHeight(column) : 0;
            int ground = areaTop + areaHeight - bank;
            if (flake.y >= ground - 1) {
                if (Config.guiSnowAccumulation) {
                    addSnow(column);
                    if (RANDOM.nextFloat() < 0.35F) {
                        addSnow(column + (RANDOM.nextBoolean() ? 1 : -1));
                    }
                }
                flake.x = areaLeft + RANDOM.nextFloat() * areaWidth;
                flake.y = areaTop - 8.0F - RANDOM.nextFloat() * 32.0F;
                flake.vy = 24.0F + RANDOM.nextFloat() * 54.0F;
                flake.drift = (RANDOM.nextFloat() - 0.5F) * 10.0F;
            }
        }
    }

    /**
     * Adds one small random hill at a time. Each step raises a handful of neighbouring columns, so the bank grows as
     * an uneven landscape instead of a flat bar: low columns stay untouched, the centre of a hill grows faster than
     * its edges, and old hills slowly merge while the snow keeps falling.
     */
    private static void growHills(float delta) {
        int intensity = Math.max(0, Config.guiSnowIntensity);
        if (intensity <= 0) {
            return;
        }
        float widthScale = Math.max(0.35F, areaWidth / (float) HILL_REFERENCE_WIDTH);
        float intensityScale = Math.min(2.0F, intensity / 60.0F);
        hillTimer += delta * widthScale * intensityScale;
        while (hillTimer >= HILL_INTERVAL) {
            hillTimer -= HILL_INTERVAL;
            addHill();
        }
    }

    private static void addHill() {
        int maximum = maximumBankHeight();
        int center = RANDOM.nextInt(areaWidth);
        int radius = 1 + RANDOM.nextInt(4);
        int peak = 2 + RANDOM.nextInt(3);

        for (int offset = -radius; offset <= radius; offset++) {
            int amount = peak - Math.abs(offset) * peak / (radius + 1);
            if (amount <= 0) {
                continue;
            }
            int column = center + offset;
            if (column < 0) {
                column += areaWidth;
            } else if (column >= areaWidth) {
                column -= areaWidth;
            }
            if (accumulation[column] < maximum) {
                accumulation[column] = Math.min(maximum, accumulation[column] + amount);
            }
        }
    }

    private static int maximumBankHeight() {
        int percent = Math.max(0, Math.min(100, Config.guiSnowMaxHeightPercent));
        return Math.max(1, areaHeight * percent / 100);
    }

    private static int bankHeight(int column) {
        return Math.min(accumulation[column], maximumBankHeight());
    }

    private static void addSnow(int column) {
        if (column < 0 || column >= areaWidth) {
            return;
        }
        int maximum = maximumBankHeight();
        if (accumulation[column] < maximum) {
            accumulation[column]++;
        }
    }

    private static Flake newFlake(boolean anywhere) {
        Flake flake = new Flake();
        flake.x = areaLeft + RANDOM.nextFloat() * areaWidth;
        flake.y = anywhere ? areaTop + RANDOM.nextFloat() * areaHeight : areaTop - 8.0F - RANDOM.nextFloat() * 32.0F;
        flake.vy = 24.0F + RANDOM.nextFloat() * 54.0F;
        flake.drift = (RANDOM.nextFloat() - 0.5F) * 10.0F;
        flake.size = 1 + RANDOM.nextInt(2);
        return flake;
    }

    private static void draw() {
        boolean bank = Config.guiSnowAccumulation;
        boolean flakes = Config.guiSnowfall;
        if (!bank && !flakes) {
            return;
        }

        GuiRenderState.push();
        try {
            GuiRenderState.beginGui2d(false);
            Tessellator tessellator = Tessellator.instance;
            tessellator.startDrawingQuads();

            if (bank) {
                drawBank(tessellator);
            }
            if (flakes) {
                drawFlakes(tessellator);
            }

            tessellator.draw();
        } finally {
            GuiRenderState.pop();
        }
    }

    private static void drawBank(Tessellator tessellator) {
        int bottom = areaTop + areaHeight;
        int maximum = maximumBankHeight();
        int x = 0;
        while (x < areaWidth) {
            int height = Math.min(accumulation[x], maximum);
            if (height <= 0) {
                x++;
                continue;
            }
            int shade = bodyShade(x);
            int end = x + 1;
            while (end < areaWidth) {
                int nextHeight = Math.min(accumulation[end], maximum);
                if (nextHeight != height || bodyShade(end) != shade) {
                    break;
                }
                end++;
            }

            int left = areaLeft + x;
            int right = areaLeft + end;
            int top = bottom - height;
            rectClipped(tessellator, left, top, right, bottom, shade);
            rectClipped(tessellator, left, top, right, top + 1, SNOW_SURFACE);
            if (height > 1) {
                rectClipped(tessellator, left, bottom - 1, right, bottom, SNOW_SHADOW);
            }

            int rightHeight = end < areaWidth ? Math.min(accumulation[end], maximum) : 0;
            if (height > rightHeight) {
                int edgeX = right - 1;
                rectClipped(tessellator, edgeX, top, right, bottom - rightHeight, SNOW_EDGE);
            }
            x = end;
        }
    }

    private static int bodyShade(int column) {
        int variant = (column * 0x9E3779B1) >>> 28;
        if (variant < 4) {
            return SNOW_BODY_LIGHT;
        }
        if (variant < 7) {
            return SNOW_BODY_DARK;
        }
        return SNOW_BODY;
    }

    private static void drawFlakes(Tessellator tessellator) {
        for (Flake flake : FLAKES) {
            int size = flake.size;
            int drawX = (int) Math.floor(flake.x);
            int drawY = (int) Math.floor(flake.y);
            if (!SnowGuiElements.isRectOccluded(drawX, drawY, size, size)) {
                rect(tessellator, drawX, drawY, drawX + size, drawY + size, FLAKE_COLOR);
            }
        }
    }

    private static void rectClipped(Tessellator tessellator, int left, int top, int right, int bottom, int color) {
        List<SnowGuiRect> occluding = SnowGuiElements.occludingRects();
        if (occluding.isEmpty()) {
            rect(tessellator, left, top, right, bottom, color);
            return;
        }
        rectClippedAt(tessellator, left, top, right, bottom, color, occluding, 0);
    }

    private static void rectClippedAt(Tessellator tessellator, int left, int top, int right, int bottom, int color,
        List<SnowGuiRect> occluding, int idx) {
        if (bottom <= top || right <= left) {
            return;
        }
        for (int i = idx, n = occluding.size(); i < n; i++) {
            SnowGuiRect occ = occluding.get(i);
            if (right <= occ.x || left >= occ.x + occ.width || bottom <= occ.y || top >= occ.y + occ.height) {
                continue;
            }
            if (occ.y > top) {
                rectClippedAt(tessellator, left, top, right, Math.min(bottom, occ.y), color, occluding, i + 1);
            }
            if (occ.y + occ.height < bottom) {
                rectClippedAt(
                    tessellator,
                    left,
                    Math.max(top, occ.y + occ.height),
                    right,
                    bottom,
                    color,
                    occluding,
                    i + 1);
            }
            return;
        }
        rect(tessellator, left, top, right, bottom, color);
    }

    private static void rect(Tessellator tessellator, int left, int top, int right, int bottom, int color) {
        float alpha = (color >>> 24 & 255) / 255.0F;
        float red = (color >>> 16 & 255) / 255.0F;
        float green = (color >>> 8 & 255) / 255.0F;
        float blue = (color & 255) / 255.0F;
        tessellator.setColorRGBA_F(red, green, blue, alpha);
        tessellator.addVertex(left, bottom, 0.0D);
        tessellator.addVertex(right, bottom, 0.0D);
        tessellator.addVertex(right, top, 0.0D);
        tessellator.addVertex(left, top, 0.0D);
    }

    private static final class Flake {

        private float x;
        private float y;
        private float vy;
        private float drift;
        private int size;
    }
}
