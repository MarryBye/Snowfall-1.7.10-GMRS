package com.marrybye.snowfall.client;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.renderer.Tessellator;

import org.lwjgl.opengl.GL11;

import com.marrybye.snowfall.Config;

/**
 * Falling snow over an open screen. Flakes of three sizes drift down across the whole screen, the small ones far away
 * and slow, and build a {@link SnowBank} along the bottom edge. Gusts drop more snow in one place for a while, so a
 * hill rises there and crumbles when it gets too steep. The simulator is reset whenever another screen is opened,
 * so every menu starts clean.
 */
public final class SnowGuiOverlay {

    private static final int SNOW_SURFACE = 0xFFFFFFFF;
    private static final int SNOW_TOP = 0xFFF3F9FF;
    private static final int SNOW_DEEP = 0xFFB4CEE8;
    private static final int CUBE_LIGHT = 0xFFFFFFFF;
    private static final int CUBE_SHADE = 0xFFD3E4F4;
    /** Flake colors by size, distant flakes are fainter. */
    private static final int[] FLAKE_COLORS = { 0x8CE6F1FF, 0xD2F4F9FF, 0xF5FFFFFF };
    /** Depth at which the snow has its darkest color. */
    private static final float DEEP = 70.0F;

    /** Snow that reaches the bank every second at the reference width, in square pixels. */
    private static final float GROWTH = 80.0F;
    private static final int REFERENCE_WIDTH = 640;
    private static final float GUST_RADIUS = 8.0F;
    /** Every so many flakes is a lump that falls apart on the bank. */
    private static final int LUMP_CHANCE = 9;

    private static final Random RANDOM = new Random();
    private static final List<Flake> FLAKES = new ArrayList<Flake>();

    /** Places that get more snow and the time when each of them moves on. */
    private static final float[] GUST_CENTERS = new float[2];
    private static final float[] GUST_ENDS = new float[GUST_CENTERS.length];

    private static GuiScreen currentScreen;
    private static int areaLeft;
    private static int areaTop;
    private static int areaWidth;
    private static int areaHeight;
    private static long lastFrame;
    private static float time;
    private static float pendingSnow;
    private static SnowBank bank;

    private SnowGuiOverlay() {}

    /** Clears the bank and the flakes. Called when a screen is initialized or reopened. */
    public static void reset() {
        currentScreen = null;
        areaWidth = 0;
        areaHeight = 0;
        bank = null;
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
        bank = new SnowBank(width, RANDOM);
        time = 0.0F;
        Arrays.fill(GUST_ENDS, 0.0F);
        pendingSnow = 0.0F;
        lastFrame = 0L;
        FLAKES.clear();
        int initialFlakes = Config.guiSnowfall ? desiredCount() / 2 : 0;
        for (int i = 0; i < initialFlakes; i++) {
            Flake flake = new Flake();
            startFlake(flake);
            flake.y = areaTop + RANDOM.nextFloat() * areaHeight;
            FLAKES.add(flake);
        }
    }

    private static int desiredCount() {
        return Math.max(0, Math.min(240, Config.guiSnowIntensity * 3 / 2));
    }

    private static void update(float delta) {
        time += delta;
        int desired = Config.guiSnowfall ? desiredCount() : 0;
        while (FLAKES.size() < desired) {
            Flake flake = new Flake();
            startFlake(flake);
            FLAKES.add(flake);
        }
        while (FLAKES.size() > desired) {
            FLAKES.remove(FLAKES.size() - 1);
        }

        if (Config.guiSnowAccumulation) {
            bank.setMaximum(maximumBankHeight());
            // The flakes that land share this snow, so its amount does not depend on their number.
            pendingSnow += delta * GROWTH
                * Math.max(0.35F, areaWidth / (float) REFERENCE_WIDTH)
                * Math.max(0.0F, Math.min(2.0F, Config.guiSnowIntensity / 60.0F));
            if (!Config.guiSnowfall && pendingSnow >= 6.0F) {
                bank.add(landingPosition(), pendingSnow);
                pendingSnow = 0.0F;
            }
            bank.update(delta);
        }

        float wind = (float) Math.sin(time * 0.23F) * 5.0F + (float) Math.sin(time * 0.61F) * 3.0F;
        for (Flake flake : FLAKES) {
            flake.y += flake.speed * delta;
            flake.x += (flake.drift + wind * flake.size
                + (float) Math.sin(time * flake.swayRate + flake.phase) * flake.sway) * delta;
            if (flake.x < 0.0F) {
                flake.x += areaWidth;
            } else if (flake.x >= areaWidth) {
                flake.x -= areaWidth;
            }

            float snow = Config.guiSnowAccumulation ? bank.surfaceAt(flake.x) : 0.0F;
            if (flake.y + flake.size < areaTop + areaHeight - snow) {
                continue;
            }
            if (Config.guiSnowAccumulation) {
                land(flake, snow);
            }
            startFlake(flake);
        }
    }

    private static void land(Flake flake, float height) {
        if (flake.lump) {
            float area = Math.min(pendingSnow, 40.0F);
            pendingSnow -= area;
            bank.burst(flake.x, height, area);
        } else {
            float area = Math.min(pendingSnow, flake.size * 5.0F);
            pendingSnow -= area;
            bank.add(flake.x, area);
        }
    }

    /** Most of the snow falls around the gusts, the rest anywhere. */
    private static float landingPosition() {
        int gust = RANDOM.nextInt(GUST_CENTERS.length + 1);
        if (gust == GUST_CENTERS.length) {
            return RANDOM.nextFloat() * areaWidth;
        }
        if (time >= GUST_ENDS[gust]) {
            GUST_CENTERS[gust] = RANDOM.nextFloat() * areaWidth;
            GUST_ENDS[gust] = time + 8.0F + RANDOM.nextFloat() * 16.0F;
        }
        // Snow beyond an edge comes back, otherwise it would pile up there.
        float x = Math.abs(GUST_CENTERS[gust] + (float) RANDOM.nextGaussian() * GUST_RADIUS);
        return Math.max(0.0F, Math.min(areaWidth - 1.0F, x < areaWidth ? x : 2.0F * areaWidth - x));
    }

    private static int maximumBankHeight() {
        int percent = Math.max(0, Math.min(100, Config.guiSnowMaxHeightPercent));
        return Math.max(1, areaHeight * percent / 100);
    }

    private static void startFlake(Flake flake) {
        flake.lump = RANDOM.nextInt(LUMP_CHANCE) == 0;
        flake.size = flake.lump ? 3 : 1 + RANDOM.nextInt(2);
        flake.x = landingPosition();
        flake.y = areaTop - 8.0F - RANDOM.nextFloat() * 32.0F;
        flake.speed = 14.0F + flake.size * 14.0F + RANDOM.nextFloat() * 16.0F;
        flake.drift = (RANDOM.nextFloat() - 0.5F) * 8.0F;
        flake.sway = 4.0F + RANDOM.nextFloat() * 10.0F;
        flake.swayRate = 0.8F + RANDOM.nextFloat() * 1.4F;
        flake.phase = RANDOM.nextFloat() * 6.28F;
    }

    private static void draw() {
        GuiRenderState.push();
        try {
            GuiRenderState.beginGui2d(false);
            // The snow gets darker with depth.
            GL11.glShadeModel(GL11.GL_SMOOTH);
            Tessellator tessellator = Tessellator.instance;
            tessellator.startDrawingQuads();
            if (Config.guiSnowfall) {
                drawFlakes(tessellator);
            }
            if (Config.guiSnowAccumulation) {
                drawBank(tessellator);
                drawCubes(tessellator);
            }
            tessellator.draw();
        } finally {
            GL11.glShadeModel(GL11.GL_FLAT);
            GuiRenderState.pop();
        }
    }

    private static void drawBank(Tessellator tessellator) {
        float bottom = areaTop + areaHeight;
        int columns = bank.columns();
        for (int i = 0; i < columns; i++) {
            float height = bank.surface(i);
            if (height < 0.1F) {
                continue;
            }
            float left = areaLeft + i * SnowBank.CELL;
            float right = Math.min(left + SnowBank.CELL, areaLeft + areaWidth);
            float top = bottom - height;
            float body = Math.min(bottom, top + 1.0F);
            float deep = Math.min(bottom, body + DEEP);
            rectClipped(tessellator, left, top, right, body, SNOW_SURFACE, SNOW_SURFACE);
            rectClipped(tessellator, left, body, right, deep, SNOW_TOP, mix(SNOW_TOP, SNOW_DEEP, (deep - body) / DEEP));
            rectClipped(tessellator, left, deep, right, bottom, SNOW_DEEP, SNOW_DEEP);
        }
    }

    private static void drawCubes(Tessellator tessellator) {
        float bottom = areaTop + areaHeight;
        for (SnowBank.Cube cube : bank.cubes()) {
            float left = areaLeft + cube.x - SnowBank.CELL / 2.0F;
            float top = bottom - cube.y - SnowBank.CELL;
            rectClipped(tessellator, left, top, left + SnowBank.CELL, top + SnowBank.CELL, CUBE_LIGHT, CUBE_SHADE);
        }
    }

    private static void drawFlakes(Tessellator tessellator) {
        for (Flake flake : FLAKES) {
            int size = flake.size;
            float left = areaLeft + flake.x - size / 2.0F;
            if (!SnowGuiElements.isRectOccluded((int) Math.floor(left), (int) Math.floor(flake.y), size, size)) {
                int color = FLAKE_COLORS[size - 1];
                rect(tessellator, left, flake.y, left + size, flake.y + size, color, color);
            }
        }
    }

    private static void rectClipped(Tessellator tessellator, float left, float top, float right, float bottom,
        int topColor, int bottomColor) {
        rectClippedAt(
            tessellator,
            left,
            top,
            right,
            bottom,
            topColor,
            bottomColor,
            SnowGuiElements.occludingRects(),
            0);
    }

    private static void rectClippedAt(Tessellator tessellator, float left, float top, float right, float bottom,
        int topColor, int bottomColor, List<SnowGuiRect> occluding, int idx) {
        if (bottom <= top || right <= left) {
            return;
        }
        for (int i = idx, n = occluding.size(); i < n; i++) {
            SnowGuiRect occ = occluding.get(i);
            int occBottom = occ.y + occ.height;
            if (right <= occ.x || left >= occ.x + occ.width || bottom <= occ.y || top >= occBottom) {
                continue;
            }
            if (occ.y > top) {
                int color = mix(topColor, bottomColor, (occ.y - top) / (bottom - top));
                rectClippedAt(tessellator, left, top, right, occ.y, topColor, color, occluding, i + 1);
            }
            if (occBottom < bottom) {
                int color = mix(topColor, bottomColor, (occBottom - top) / (bottom - top));
                rectClippedAt(tessellator, left, occBottom, right, bottom, color, bottomColor, occluding, i + 1);
            }
            return;
        }
        rect(tessellator, left, top, right, bottom, topColor, bottomColor);
    }

    private static int mix(int from, int to, float part) {
        int result = 0;
        for (int shift = 0; shift <= 24; shift += 8) {
            int a = from >>> shift & 255;
            int b = to >>> shift & 255;
            result |= Math.round(a + (b - a) * part) << shift;
        }
        return result;
    }

    private static void rect(Tessellator tessellator, float left, float top, float right, float bottom, int topColor,
        int bottomColor) {
        color(tessellator, bottomColor);
        tessellator.addVertex(left, bottom, 0.0D);
        tessellator.addVertex(right, bottom, 0.0D);
        color(tessellator, topColor);
        tessellator.addVertex(right, top, 0.0D);
        tessellator.addVertex(left, top, 0.0D);
    }

    private static void color(Tessellator tessellator, int color) {
        tessellator.setColorRGBA(color >>> 16 & 255, color >>> 8 & 255, color & 255, color >>> 24);
    }

    /** {@code x} counts from the left edge of the area. */
    private static final class Flake {

        private float x;
        private float y;
        private float speed;
        private float drift;
        private float sway;
        private float swayRate;
        private float phase;
        private int size;
        private boolean lump;
    }
}
