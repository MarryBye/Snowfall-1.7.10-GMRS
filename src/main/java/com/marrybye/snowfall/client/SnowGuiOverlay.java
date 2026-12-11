package com.marrybye.snowfall.client;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.renderer.Tessellator;

import org.lwjgl.opengl.GL11;

import com.marrybye.snowfall.Config;

/**
 * Snow falling over an open screen. Flakes spawn above the screen or container panel, fall down and build a small
 * pixel bank along its top edge. The simulator resets whenever the player opens another screen.
 */
public final class SnowGuiOverlay {

    private static final int SNOW_WHITE = 0xFFEAF4FF;
    private static final int SNOW_SHADOW = 0x80A8CCE8;
    private static final int FLAKE_COLOR = 0xF2FFFFFF;

    private static final Random RANDOM = new Random();
    private static final List<Flake> FLAKES = new ArrayList<Flake>();

    private static GuiScreen currentScreen;
    private static int areaLeft;
    private static int areaTop;
    private static int areaWidth;
    private static int areaHeight;
    private static long lastFrame;
    private static int[] accumulation;
    private static int[] capHeights;
    private static int capSeed;
    private static int targetCount;
    private static float spawnTop;

    private SnowGuiOverlay() {}

    public static void render(GuiScreen screen, int left, int top, int width, int height) {
        if (screen == null || width <= 0 || height <= 0) {
            return;
        }
        if (!Config.enabled || !Config.guiSnowfall && !Config.guiSnowAccumulation && !Config.guiSnowCover) {
            return;
        }
        if (screen != currentScreen || left != areaLeft
            || top != areaTop
            || width != areaWidth
            || height != areaHeight) {
            reset(screen, left, top, width, height);
        }

        long now = Minecraft.getSystemTime();
        float delta = Math.min(0.1F, Math.max(0.0F, (now - lastFrame) / 1000.0F));
        lastFrame = now;

        update(delta);
        draw();
    }

    private static void reset(GuiScreen screen, int left, int top, int width, int height) {
        currentScreen = screen;
        areaLeft = left;
        areaTop = top;
        areaWidth = width;
        areaHeight = height;
        lastFrame = Minecraft.getSystemTime() - 16L;
        spawnTop = top > 2 ? -8.0F : -40.0F;
        capSeed = screen.getClass()
            .getName()
            .hashCode();
        accumulation = new int[width];
        capHeights = new int[width];
        for (int x = 0; x < width; x++) {
            int hash = x * 7349 + capSeed * 31;
            hash ^= hash >>> 11;
            hash *= 0x5bd1e995;
            hash ^= hash >>> 13;
            capHeights[x] = 1 + Math.abs(hash % 3);
        }
        targetCount = Math.max(0, Math.min(240, Config.guiSnowIntensity * 3 / 2));
        FLAKES.clear();
        for (int i = 0; i < targetCount / 2; i++) {
            FLAKES.add(newFlake(true));
        }
    }

    private static void update(float delta) {
        int desired = Math.max(0, Math.min(240, Config.guiSnowIntensity * 3 / 2));
        targetCount = desired;
        while (Config.guiSnowfall && FLAKES.size() < desired) {
            FLAKES.add(newFlake(false));
        }
        while (FLAKES.size() > desired) {
            FLAKES.remove(FLAKES.size() - 1);
        }
        if (!Config.guiSnowfall) {
            FLAKES.clear();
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

            int bank = Config.guiSnowAccumulation ? accumulation[column] : 0;
            if (flake.y >= areaTop - bank - 1) {
                if (Config.guiSnowAccumulation && accumulation[column] < Config.guiSnowMaxHeight) {
                    accumulation[column]++;
                }
                flake.x = areaLeft + RANDOM.nextFloat() * areaWidth;
                flake.y = spawnTop - RANDOM.nextFloat() * 24.0F;
                flake.vy = 24.0F + RANDOM.nextFloat() * 54.0F;
                flake.drift = (RANDOM.nextFloat() - 0.5F) * 10.0F;
            }
        }
    }

    private static Flake newFlake(boolean anywhere) {
        Flake flake = new Flake();
        flake.x = areaLeft + RANDOM.nextFloat() * areaWidth;
        flake.y = anywhere ? areaTop - RANDOM.nextFloat() * areaHeight : spawnTop - RANDOM.nextFloat() * 24.0F;
        flake.vy = 24.0F + RANDOM.nextFloat() * 54.0F;
        flake.drift = (RANDOM.nextFloat() - 0.5F) * 10.0F;
        flake.size = 1 + RANDOM.nextInt(2);
        return flake;
    }

    private static void draw() {
        boolean cover = Config.guiSnowCover;
        boolean bank = Config.guiSnowAccumulation;
        boolean flakes = Config.guiSnowfall;
        if (!cover && !bank && !flakes) {
            return;
        }

        boolean depthEnabled = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        boolean blendEnabled = GL11.glIsEnabled(GL11.GL_BLEND);
        boolean textureEnabled = GL11.glIsEnabled(GL11.GL_TEXTURE_2D);
        boolean lightingEnabled = GL11.glIsEnabled(GL11.GL_LIGHTING);

        GL11.glEnable(GL11.GL_BLEND);
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        GL11.glDisable(GL11.GL_LIGHTING);
        GL11.glDisable(GL11.GL_DEPTH_TEST);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);

        Tessellator tessellator = Tessellator.instance;
        tessellator.startDrawingQuads();

        if (cover || bank) {
            for (int x = 0; x < areaWidth; x++) {
                int height = cover ? capHeights[x] : 0;
                if (bank) {
                    height = Math.max(height, accumulation[x]);
                }
                if (height <= 0) {
                    continue;
                }
                int drawLeft = areaLeft + x;
                int drawTop = areaTop - height;
                rect(tessellator, drawLeft, drawTop, drawLeft + 1, areaTop, SNOW_WHITE);
                if (height > 1) {
                    rect(tessellator, drawLeft, areaTop - 1, drawLeft + 1, areaTop, SNOW_SHADOW);
                }
            }
        }

        if (flakes) {
            for (Flake flake : FLAKES) {
                int size = flake.size;
                rect(
                    tessellator,
                    (int) Math.floor(flake.x),
                    (int) Math.floor(flake.y),
                    (int) Math.floor(flake.x) + size,
                    (int) Math.floor(flake.y) + size,
                    FLAKE_COLOR);
            }
        }

        tessellator.draw();

        if (depthEnabled) {
            GL11.glEnable(GL11.GL_DEPTH_TEST);
        } else {
            GL11.glDisable(GL11.GL_DEPTH_TEST);
        }
        if (blendEnabled) {
            GL11.glEnable(GL11.GL_BLEND);
        } else {
            GL11.glDisable(GL11.GL_BLEND);
        }
        if (textureEnabled) {
            GL11.glEnable(GL11.GL_TEXTURE_2D);
        } else {
            GL11.glDisable(GL11.GL_TEXTURE_2D);
        }
        if (lightingEnabled) {
            GL11.glEnable(GL11.GL_LIGHTING);
        } else {
            GL11.glDisable(GL11.GL_LIGHTING);
        }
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
