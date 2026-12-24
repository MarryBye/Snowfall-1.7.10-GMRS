package com.marrybye.snowfall.client;

import java.util.Random;

import net.minecraft.block.material.Material;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.init.Blocks;
import net.minecraft.util.IIcon;
import net.minecraft.util.MathHelper;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.EnumSkyBlock;
import net.minecraft.world.World;
import net.minecraftforge.client.event.EntityViewRenderEvent;
import net.minecraftforge.client.event.RenderWorldLastEvent;

import org.lwjgl.opengl.GL11;

import com.marrybye.snowfall.common.world.DesertWeather;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;

/**
 * Draws the sandstorm of deserts: grains of the vanilla sand texture and dust puffs fly sideways with the wind, and
 * sand coloured fog closes in. Every grain is a function of the world time, so nothing is simulated or stored.
 */
public class SandstormRenderer {

    private static final ResourceLocation PARTICLES = new ResourceLocation("textures/particle/particles.png");

    private static final int GRAINS = 7000;
    private static final int PUFFS = 140;
    /** The grains fill a cube around the camera and wrap around at its sides. */
    private static final int RANGE = 12;
    private static final double GRAIN_BOX = 2.0D * RANGE - 2.0D;
    private static final int GRID = 2 * RANGE + 1;
    /** Blocks per tick. */
    private static final double WIND_X = 0.85D;
    private static final double WIND_Y = -0.05D;
    private static final double WIND_Z = 0.35D;
    /** Length of a grain in ticks of its own flight. */
    private static final double STREAK = 0.35D;

    private static final float FOG_RED = 0.80F;
    private static final float FOG_GREEN = 0.70F;
    private static final float FOG_BLUE = 0.48F;
    private static final float FOG_DISTANCE = 40.0F;
    private static final float SKY_FOG_DISTANCE = 12.0F;

    /** Shells of dust around the camera, near to far, that stand in for the fog under a shader pack. */
    private static final double[] SHELLS = { 6.0D, 9.0D, 12.0D, 15.0D, 19.0D, 23.0D, 28.0D, 34.0D, 41.0D, 50.0D };
    private static final float SHELL_ALPHA = 0.13F;
    private static final int SHELL_SIDES = 24;
    private static final int SHELL_RINGS = 12;

    /** x, y, z in the box, speed, size and texture offset of every grain, all from 0 to 1. */
    private static final float[] SEEDS = new float[(GRAINS + PUFFS) * 6];

    static {
        Random random = new Random(1710L);
        for (int i = 0; i < SEEDS.length; i++) {
            SEEDS[i] = random.nextFloat();
        }
    }

    /** Lowest open height per column around the camera, or MAX_VALUE where no sand flies. */
    private final int[] floor = new int[GRID * GRID];
    private int gridX;
    private int gridZ;
    private World gridWorld;
    /** How far the storm surrounds the camera, from 0 to 1, for the fog. */
    private float haze;
    private float previousHaze;

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft minecraft = Minecraft.getMinecraft();
        World world = minecraft.theWorld;
        EntityLivingBase view = minecraft.renderViewEntity;
        if (world == null || view == null) {
            gridWorld = null;
            haze = 0.0F;
            previousHaze = 0.0F;
            return;
        }
        if (minecraft.isGamePaused()) {
            return;
        }
        boolean changed = gridWorld != world;
        float target = 0.0F;
        if (world.getRainStrength(1.0F) > 0.0F) {
            float share = sampleColumns(world, view);
            int light = world.getSavedLightValue(
                EnumSkyBlock.Sky,
                MathHelper.floor_double(view.posX),
                MathHelper.clamp_int(MathHelper.floor_double(view.posY), 0, 255),
                MathHelper.floor_double(view.posZ));
            target = share * light / 15.0F;
        } else {
            gridWorld = null;
        }
        previousHaze = changed ? target : haze;
        haze = changed ? target : haze + MathHelper.clamp_float(target - haze, -0.05F, 0.05F);
    }

    /** Fills the height grid and returns the share of storm columns in it. */
    private float sampleColumns(World world, EntityLivingBase view) {
        gridWorld = world;
        gridX = MathHelper.floor_double(view.posX) - RANGE;
        gridZ = MathHelper.floor_double(view.posZ) - RANGE;
        int storm = 0;
        for (int x = 0; x < GRID; x++) {
            for (int z = 0; z < GRID; z++) {
                boolean desert = DesertWeather.isStormColumn(world, gridX + x, gridZ + z);
                floor[x * GRID + z] = desert ? world.getPrecipitationHeight(gridX + x, gridZ + z) : Integer.MAX_VALUE;
                if (desert) {
                    storm++;
                }
            }
        }
        return (float) storm / (GRID * GRID);
    }

    private float fogStrength(EntityViewRenderEvent event) {
        World world = Minecraft.getMinecraft().theWorld;
        if (world == null || event.block.getMaterial() == Material.water
            || event.block.getMaterial() == Material.lava) {
            return 0.0F;
        }
        float partial = (float) event.renderPartialTicks;
        return (previousHaze + (haze - previousHaze) * partial) * world.getRainStrength(partial);
    }

    @SubscribeEvent
    public void onFogColor(EntityViewRenderEvent.FogColors event) {
        float strength = fogStrength(event);
        if (strength <= 0.0F) {
            return;
        }
        float light = daylight(Minecraft.getMinecraft().theWorld, (float) event.renderPartialTicks);
        event.red += (FOG_RED * light - event.red) * strength;
        event.green += (FOG_GREEN * light - event.green) * strength;
        event.blue += (FOG_BLUE * light - event.blue) * strength;
    }

    @SubscribeEvent
    public void onRenderFog(EntityViewRenderEvent.RenderFogEvent event) {
        float strength = fogStrength(event);
        if (strength <= 0.0F) {
            return;
        }
        boolean sky = event.fogMode < 0;
        float far = event.farPlaneDistance;
        float end = Math.min(far, sky ? SKY_FOG_DISTANCE : FOG_DISTANCE);
        GL11.glFogf(GL11.GL_FOG_START, sky ? 0.0F : far * 0.75F * (1.0F - strength));
        GL11.glFogf(GL11.GL_FOG_END, far + (end - far) * strength);
    }

    @SubscribeEvent
    public void onRenderWorldLast(RenderWorldLastEvent event) {
        Minecraft minecraft = Minecraft.getMinecraft();
        World world = minecraft.theWorld;
        if (world == null || gridWorld != world) {
            return;
        }
        float rain = world.getRainStrength(event.partialTicks);
        if (rain <= 0.0F || !hasStorm()) {
            return;
        }
        int particles = minecraft.gameSettings.particleSetting;
        double time = (world.getTotalWorldTime() % 1728000L) + event.partialTicks;

        GL11.glPushAttrib(
            GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT | GL11.GL_CURRENT_BIT);
        GL11.glEnable(GL11.GL_TEXTURE_2D);
        GL11.glDisable(GL11.GL_LIGHTING);
        GL11.glDisable(GL11.GL_CULL_FACE);
        GL11.glEnable(GL11.GL_BLEND);
        OpenGlHelper.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
        GL11.glAlphaFunc(GL11.GL_GREATER, 0.004F);
        GL11.glDepthMask(false);
        // The lightmap turns blue in bad weather, so the sand is shaded like the fog instead.
        float light = daylight(world, event.partialTicks);

        if (SnowShaderCompat.isShaderPackInUse()) {
            minecraft.getTextureManager()
                .bindTexture(TextureMap.locationBlocksTexture);
            drawShells((previousHaze + (haze - previousHaze) * event.partialTicks) * rain, light);
        }
        minecraft.getTextureManager()
            .bindTexture(PARTICLES);
        drawPuffs(PUFFS >> particles, time, rain, light);
        minecraft.getTextureManager()
            .bindTexture(TextureMap.locationBlocksTexture);
        drawGrains(GRAINS >> particles, time, rain, light);

        GL11.glPopAttrib();
    }

    private static float daylight(World world, float partialTicks) {
        return Math.max(0.06F, world.getSunBrightness(partialTicks));
    }

    private boolean hasStorm() {
        for (int height : floor) {
            if (height != Integer.MAX_VALUE) {
                return true;
            }
        }
        return false;
    }

    /** The depth test cuts every shell at the terrain, so distant things lie behind more of them, as in fog. */
    private static void drawShells(float strength, float light) {
        if (strength <= 0.0F) {
            return;
        }
        IIcon icon = Blocks.sand.getIcon(1, 0);
        double u = icon.getInterpolatedU(8.5D);
        double v = icon.getInterpolatedV(8.5D);
        Tessellator tessellator = Tessellator.instance;
        tessellator.startDrawingQuads();
        tessellator.setBrightness(15 << 20);
        tessellator.setNormal(0.0F, 1.0F, 0.0F);
        tessellator.setColorRGBA_F(light, 0.88F * light, 0.80F * light, SHELL_ALPHA * strength);
        for (int shell = SHELLS.length - 1; shell >= 0; shell--) {
            for (int ring = 0; ring < SHELL_RINGS; ring++) {
                double low = Math.PI * ring / SHELL_RINGS - Math.PI * 0.5D;
                double high = Math.PI * (ring + 1) / SHELL_RINGS - Math.PI * 0.5D;
                for (int side = 0; side < SHELL_SIDES; side++) {
                    double left = 2.0D * Math.PI * side / SHELL_SIDES;
                    double right = 2.0D * Math.PI * (side + 1) / SHELL_SIDES;
                    addShellVertex(tessellator, SHELLS[shell], low, left, u, v);
                    addShellVertex(tessellator, SHELLS[shell], high, left, u, v);
                    addShellVertex(tessellator, SHELLS[shell], high, right, u, v);
                    addShellVertex(tessellator, SHELLS[shell], low, right, u, v);
                }
            }
        }
        tessellator.draw();
    }

    private static void addShellVertex(Tessellator tessellator, double radius, double pitch, double yaw, double u,
        double v) {
        double flat = radius * Math.cos(pitch);
        tessellator.addVertexWithUV(flat * Math.cos(yaw), radius * Math.sin(pitch), flat * Math.sin(yaw), u, v);
    }

    private void drawGrains(int count, double time, float rain, float light) {
        IIcon icon = Blocks.sand.getIcon(1, 0);
        Tessellator tessellator = Tessellator.instance;
        tessellator.startDrawingQuads();
        tessellator.setBrightness(15 << 20);
        tessellator.setNormal(0.0F, 1.0F, 0.0F);
        for (int i = 0; i < count; i++) {
            int seed = i * 6;
            double speed = 0.8D + 0.5D * SEEDS[seed + 3];
            double x = wrap(SEEDS[seed], WIND_X * speed * time, RenderManager.renderPosX);
            double z = wrap(SEEDS[seed + 2], WIND_Z * speed * time, RenderManager.renderPosZ);
            double flutter = 0.35D * Math.sin(time * 0.13D + SEEDS[seed + 5] * 40.0D);
            double y = wrap(SEEDS[seed + 1], WIND_Y * speed * time + flutter, RenderManager.renderPosY);
            double distance = Math.sqrt(x * x + y * y + z * z);
            float alpha = fade(distance, 1.5D) * rain;
            if (alpha <= 0.0F || !isOpen(x, y, z)) {
                continue;
            }
            double dx = WIND_X * speed * STREAK * 0.5D;
            double dy = WIND_Y * speed * STREAK * 0.5D;
            double dz = WIND_Z * speed * STREAK * 0.5D;
            // The width of the streak is turned towards the camera.
            double sideX = dy * z - dz * y;
            double sideY = dz * x - dx * z;
            double sideZ = dx * y - dy * x;
            double length = Math.sqrt(sideX * sideX + sideY * sideY + sideZ * sideZ);
            if (length < 1.0E-4D) {
                continue;
            }
            double width = (0.007D + 0.014D * SEEDS[seed + 4]) / length;
            sideX *= width;
            sideY *= width;
            sideZ *= width;
            double texel = (int) (SEEDS[seed + 5] * 14.0F);
            double texelV = (int) (SEEDS[seed + 4] * 14.0F);
            double u = icon.getInterpolatedU(texel);
            double u2 = icon.getInterpolatedU(texel + 2.0D);
            double v = icon.getInterpolatedV(texelV);
            double v2 = icon.getInterpolatedV(texelV + 1.0D);
            tessellator.setColorRGBA_F(light, 0.90F * light, 0.82F * light, alpha);
            tessellator.addVertexWithUV(x - dx - sideX, y - dy - sideY, z - dz - sideZ, u, v);
            tessellator.addVertexWithUV(x - dx + sideX, y - dy + sideY, z - dz + sideZ, u, v2);
            tessellator.addVertexWithUV(x + dx + sideX, y + dy + sideY, z + dz + sideZ, u2, v2);
            tessellator.addVertexWithUV(x + dx - sideX, y + dy - sideY, z + dz - sideZ, u2, v);
        }
        tessellator.draw();
    }

    /** The vanilla smoke puff, tinted like sand and large. */
    private void drawPuffs(int count, double time, float rain, float light) {
        double yaw = Math.toRadians(RenderManager.instance.playerViewY);
        double pitch = Math.toRadians(RenderManager.instance.playerViewX);
        double rightX = Math.cos(yaw);
        double rightZ = Math.sin(yaw);
        double upX = Math.sin(yaw) * Math.sin(pitch);
        double upY = Math.cos(pitch);
        double upZ = -Math.cos(yaw) * Math.sin(pitch);
        double u = 7.0D / 16.0D;
        double u2 = 8.0D / 16.0D;
        double v2 = 1.0D / 16.0D;
        Tessellator tessellator = Tessellator.instance;
        tessellator.startDrawingQuads();
        tessellator.setBrightness(15 << 20);
        tessellator.setNormal(0.0F, 1.0F, 0.0F);
        for (int i = 0; i < count; i++) {
            int seed = (GRAINS + i) * 6;
            double speed = 0.5D + 0.3D * SEEDS[seed + 3];
            double x = wrap(SEEDS[seed], WIND_X * speed * time, RenderManager.renderPosX);
            double y = wrap(SEEDS[seed + 1], 0.0D, RenderManager.renderPosY);
            double z = wrap(SEEDS[seed + 2], WIND_Z * speed * time, RenderManager.renderPosZ);
            float alpha = fade(Math.sqrt(x * x + y * y + z * z), 4.0D) * 0.16F * rain;
            if (alpha <= 0.0F || !isOpen(x, y, z)) {
                continue;
            }
            double size = 0.8D + 1.4D * SEEDS[seed + 4];
            double rx = rightX * size;
            double rz = rightZ * size;
            double ux = upX * size;
            double uy = upY * size;
            double uz = upZ * size;
            tessellator.setColorRGBA_F(0.95F * light, 0.82F * light, 0.56F * light, alpha);
            tessellator.addVertexWithUV(x - rx - ux, y - uy, z - rz - uz, u, v2);
            tessellator.addVertexWithUV(x - rx + ux, y + uy, z - rz + uz, u, 0.0D);
            tessellator.addVertexWithUV(x + rx + ux, y + uy, z + rz + uz, u2, 0.0D);
            tessellator.addVertexWithUV(x + rx - ux, y - uy, z + rz - uz, u2, v2);
        }
        tessellator.draw();
    }

    /** Position relative to the camera of a point that drifts through the world and repeats every box. */
    private static double wrap(double seed, double drift, double camera) {
        double offset = (seed * GRAIN_BOX + drift - camera) % GRAIN_BOX;
        return (offset < 0.0D ? offset + GRAIN_BOX : offset) - GRAIN_BOX * 0.5D;
    }

    /** Hides what is right in front of the eyes and fades out towards the side of the box. */
    private static float fade(double distance, double near) {
        double edge = (GRAIN_BOX * 0.5D - distance) / 3.0D;
        return (float) Math.max(0.0D, Math.min(1.0D, Math.min(edge, (distance - near * 0.5D) / near)));
    }

    private boolean isOpen(double x, double y, double z) {
        int column = MathHelper.floor_double(x + RenderManager.renderPosX) - gridX;
        int row = MathHelper.floor_double(z + RenderManager.renderPosZ) - gridZ;
        return column >= 0 && row >= 0
            && column < GRID
            && row < GRID
            && y + RenderManager.renderPosY >= floor[column * GRID + row];
    }
}
