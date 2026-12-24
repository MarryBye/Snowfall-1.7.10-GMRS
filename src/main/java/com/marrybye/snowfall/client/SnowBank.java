package com.marrybye.snowfall.client;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/**
 * Loose snow along the bottom of a screen. The bank is a row of columns, and a slope that gets too steep breaks: small
 * cubes leave its top, tumble down and become part of the bank where they come to rest. A broken slope keeps moving
 * until it is clearly flatter, so a pile grows for a while and then crumbles instead of losing a cube now and then.
 *
 * <p>
 * Knows nothing about Minecraft: heights and positions are in GUI pixels, y points up from the bottom edge.
 */
final class SnowBank {

    /** Width of a column. */
    static final int CELL = 2;

    private static final float STEP = 1.0F / 60.0F;
    /** Height difference of neighbouring columns at which a slope breaks, and at which it comes to rest again. */
    private static final float BREAK_DIFFERENCE = 1.7F * CELL;
    private static final float REST_DIFFERENCE = 0.7F * CELL;
    /** Cubes per second that leave the top of one broken column. */
    private static final float BREAK_RATE = 14.0F;
    /** Part of a height difference that settles by itself every second. */
    private static final float SETTLE_RATE = 0.05F;
    /** How fast the drawn surface follows the real one. */
    private static final float SURFACE_SPEED = 5.0F;
    private static final float GRAVITY = 170.0F;
    private static final int MAX_CUBES = 500;

    private final Random random;
    private final int width;
    private final float[] heights;
    private final float[] surface;
    private final boolean[] broken;
    private final List<Cube> cubes = new ArrayList<Cube>();
    private float maximum;
    private float time;

    SnowBank(int width, Random random) {
        this.width = width;
        this.random = random;
        int columns = Math.max(1, (width + CELL - 1) / CELL);
        heights = new float[columns];
        surface = new float[columns];
        broken = new boolean[columns];
    }

    int columns() {
        return heights.length;
    }

    /** Height to draw, which follows the real height smoothly. */
    float surface(int column) {
        return surface[column];
    }

    float surfaceAt(float x) {
        return surface[column(x)];
    }

    List<Cube> cubes() {
        return cubes;
    }

    void setMaximum(float maximum) {
        this.maximum = maximum;
    }

    /** Lets snow of the given area sink into the bank around a position. */
    void add(float x, float area) {
        int center = column(x);
        float part = area / CELL / 4.0F;
        raise(center, part * 2.0F);
        raise(center - 1, part);
        raise(center + 1, part);
    }

    /** A lump that breaks into cubes when it hits the bank. */
    void burst(float x, float y, float area) {
        for (float left = area; left > 0.0F; left -= CELL * CELL) {
            float speed = (random.nextFloat() - 0.5F) * 56.0F;
            throwCube(x, y + 1.0F, speed, 14.0F + random.nextFloat() * 26.0F, Math.min(left, CELL * CELL));
        }
    }

    void update(float delta) {
        for (time += delta; time >= STEP; time -= STEP) {
            breakSlopes();
            moveCubes();
            for (int i = 0; i < heights.length; i++) {
                surface[i] += (heights[i] - surface[i]) * SURFACE_SPEED * STEP;
            }
        }
    }

    private void breakSlopes() {
        int last = heights.length - 1;
        // The direction changes at random: a fixed one would make the snow creep to one side.
        boolean backwards = random.nextBoolean();
        for (int n = 0; n <= last; n++) {
            int i = backwards ? last - n : n;
            float left = i > 0 ? heights[i] - heights[i - 1] : 0.0F;
            float right = i < last ? heights[i] - heights[i + 1] : 0.0F;
            float steepest = Math.max(left, right);
            if (steepest > BREAK_DIFFERENCE) broken[i] = true;
            else if (steepest < REST_DIFFERENCE) broken[i] = false;

            if (broken[i] && cubes.size() < MAX_CUBES && random.nextFloat() < BREAK_RATE * STEP) {
                // A lone column falls apart to both sides.
                boolean toLeft = left > REST_DIFFERENCE && right > REST_DIFFERENCE ? random.nextBoolean()
                    : left > right;
                float amount = Math.min(CELL, steepest / 2.0F);
                heights[i] -= amount;
                float edge = toLeft ? i * CELL - 0.5F : (i + 1) * CELL + 0.5F;
                float speed = 9.0F + random.nextFloat() * 16.0F;
                throwCube(
                    edge,
                    heights[i] + amount,
                    toLeft ? -speed : speed,
                    random.nextFloat() * 16.0F,
                    amount * CELL);
            }
            if (i < last) {
                float flow = (heights[i] - heights[i + 1]) * SETTLE_RATE * STEP;
                heights[i] -= flow;
                heights[i + 1] += flow;
            }
        }
    }

    private void moveCubes() {
        Iterator<Cube> iterator = cubes.iterator();
        while (iterator.hasNext()) {
            Cube cube = iterator.next();
            cube.age += STEP;
            cube.vy -= GRAVITY * STEP;
            float x = cube.x + cube.vx * STEP;
            if (x < 0.0F || x >= width) {
                cube.vx *= -0.4F;
                x = cube.x;
            }
            // A cube cannot climb: it bounces off a higher column.
            if (heights[column(x)] > cube.y + CELL * 1.5F) {
                cube.vx *= -0.3F;
                x = cube.x;
            }
            cube.x = x;
            cube.y += cube.vy * STEP;

            int column = column(x);
            float ground = heights[column];
            if (cube.y > ground) continue;
            cube.y = ground;

            float left = column > 0 ? ground - heights[column - 1] : 0.0F;
            float right = column < heights.length - 1 ? ground - heights[column + 1] : 0.0F;
            float slope = Math.max(left, right);
            if (slope > REST_DIFFERENCE * 0.8F && cube.age < 4.0F) {
                // Roll on with small hops, faster on a steep slope.
                float direction = left > right ? -1.0F : 1.0F;
                cube.vx = cube.vx * 0.6F + direction * Math.min(34.0F, 8.0F + slope * 3.0F) * 0.6F;
                cube.vy = 10.0F + random.nextFloat() * 14.0F;
            } else if (Math.abs(cube.vx) > 9.0F && cube.age < 4.0F) {
                cube.vx *= 0.55F;
                cube.vy = 6.0F + random.nextFloat() * 10.0F;
            } else {
                add(cube.x, cube.area);
                iterator.remove();
            }
        }
    }

    private void throwCube(float x, float y, float vx, float vy, float area) {
        if (cubes.size() >= MAX_CUBES) {
            add(x, area);
            return;
        }
        Cube cube = new Cube();
        cube.x = Math.max(0.0F, Math.min(width - 0.01F, x));
        cube.y = y;
        cube.vx = vx;
        cube.vy = vy;
        cube.area = area;
        cubes.add(cube);
    }

    private void raise(int column, float amount) {
        int i = Math.max(0, Math.min(heights.length - 1, column));
        heights[i] = Math.max(0.0F, Math.min(maximum, heights[i] + amount));
    }

    private int column(float x) {
        return Math.max(0, Math.min(heights.length - 1, (int) (x / CELL)));
    }

    /** A loose cube, {@code x} is its middle and {@code y} its bottom. */
    static final class Cube {

        float x;
        float y;
        private float vx;
        private float vy;
        private float area;
        private float age;
    }
}
