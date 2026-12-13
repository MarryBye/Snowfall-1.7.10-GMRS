package com.marrybye.snowfall.client;

import java.nio.FloatBuffer;

import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;

/**
 * Saves the fixed-function state touched by the GUI snow overlay and restores it afterwards, so screens and other
 * overlay handlers see the same OpenGL state they left behind.
 */
final class GuiRenderState {

    private static final FloatBuffer COLOR_SCRATCH = BufferUtils.createFloatBuffer(16);

    private final boolean depthTest;
    private final boolean blend;
    private final boolean texture2d;
    private final boolean lighting;
    private final boolean scissor;
    private final boolean alphaTest;
    private final boolean cullFace;
    private final int textureId;
    private final float r;
    private final float g;
    private final float b;
    private final float a;

    private GuiRenderState() {
        depthTest = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        blend = GL11.glIsEnabled(GL11.GL_BLEND);
        texture2d = GL11.glIsEnabled(GL11.GL_TEXTURE_2D);
        lighting = GL11.glIsEnabled(GL11.GL_LIGHTING);
        scissor = GL11.glIsEnabled(GL11.GL_SCISSOR_TEST);
        alphaTest = GL11.glIsEnabled(GL11.GL_ALPHA_TEST);
        cullFace = GL11.glIsEnabled(GL11.GL_CULL_FACE);
        textureId = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        COLOR_SCRATCH.clear();
        GL11.glGetFloat(GL11.GL_CURRENT_COLOR, COLOR_SCRATCH);
        r = COLOR_SCRATCH.get(0);
        g = COLOR_SCRATCH.get(1);
        b = COLOR_SCRATCH.get(2);
        a = COLOR_SCRATCH.get(3);
    }

    static GuiRenderState capture() {
        return new GuiRenderState();
    }

    /** Common state for a flat GUI pass: blended, unlit, no depth test and no clipping. */
    static void beginGui2d(boolean textured) {
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GL11.glDisable(GL11.GL_DEPTH_TEST);
        GL11.glDisable(GL11.GL_LIGHTING);
        GL11.glDisable(GL11.GL_SCISSOR_TEST);
        GL11.glEnable(GL11.GL_ALPHA_TEST);
        GL11.glDisable(GL11.GL_CULL_FACE);
        if (textured) {
            GL11.glEnable(GL11.GL_TEXTURE_2D);
        } else {
            GL11.glDisable(GL11.GL_TEXTURE_2D);
        }
        GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
    }

    void restore() {
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, textureId);
        GL11.glColor4f(r, g, b, a);
        set(GL11.GL_DEPTH_TEST, depthTest);
        set(GL11.GL_BLEND, blend);
        set(GL11.GL_TEXTURE_2D, texture2d);
        set(GL11.GL_LIGHTING, lighting);
        set(GL11.GL_SCISSOR_TEST, scissor);
        set(GL11.GL_ALPHA_TEST, alphaTest);
        set(GL11.GL_CULL_FACE, cullFace);
    }

    private static void set(int cap, boolean enabled) {
        if (enabled) {
            GL11.glEnable(cap);
        } else {
            GL11.glDisable(cap);
        }
    }
}
