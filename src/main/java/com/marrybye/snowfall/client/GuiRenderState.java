package com.marrybye.snowfall.client;

import net.minecraft.client.renderer.OpenGlHelper;

import org.lwjgl.opengl.GL11;

/**
 * Saves the fixed-function state touched by the GUI snow overlay and restores it afterwards, so screens and other
 * overlay handlers see the same OpenGL state they left behind. A single glPushAttrib/glPopAttrib pair preserves the
 * blend function including glBlendFuncSeparate, colour, texture state and enabled capabilities without GPU readbacks.
 */
final class GuiRenderState {

    private GuiRenderState() {}

    static void push() {
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_CURRENT_BIT | GL11.GL_TEXTURE_BIT);
    }

    /** Common state for a flat GUI pass: blended, unlit, no depth test and no clipping. */
    static void beginGui2d(boolean textured) {
        GL11.glEnable(GL11.GL_BLEND);
        OpenGlHelper.glBlendFunc(770, 771, 1, 0);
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

    static void pop() {
        GL11.glPopAttrib();
    }
}
