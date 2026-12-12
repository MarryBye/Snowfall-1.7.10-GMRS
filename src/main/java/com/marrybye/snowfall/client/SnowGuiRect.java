package com.marrybye.snowfall.client;

/** One rectangular UI element that receives a snow cap. */
public final class SnowGuiRect {

    public final int x;
    public final int y;
    public final int width;
    public final int height;
    /** Text fields get a thinner cap so the first text line stays readable. */
    public final boolean textField;
    /** Fixed cap height in pixels, or 0 to derive it from the element height. */
    public final int capHeight;

    public SnowGuiRect(int x, int y, int width, int height, boolean textField) {
        this(x, y, width, height, textField, 0);
    }

    public SnowGuiRect(int x, int y, int width, int height, boolean textField, int capHeight) {
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
        this.textField = textField;
        this.capHeight = capHeight;
    }

    long key() {
        return (x & 0xFFFFL) | (y & 0xFFFFL) << 16 | (width & 0xFFFFL) << 32 | (height & 0xFFFFL) << 48;
    }
}
