package com.marrybye.snowfall.client;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Map;

import javax.imageio.ImageIO;

import net.minecraft.block.Block;
import net.minecraft.block.BlockLeavesBase;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.util.IIcon;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.event.TextureStitchEvent;

import com.marrybye.snowfall.Snowfall;
import com.marrybye.snowfall.common.world.SnowSupport;

import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;

/**
 * Frosted copies of leaf textures that carry their own colour. The usual frost tint multiplies the texture, which
 * works for the grey leaves of vanilla but leaves a green texture green.
 */
public final class FrostedLeafIcons {

    private static final int METADATA_VALUES = 16;
    /** Mean saturation above which a texture counts as coloured; the grey vanilla leaves have none. */
    private static final float COLOURED_SATURATION = 0.12F;
    /** Mean brightness of the grey vanilla leaf textures, so that all frosted leaves look alike. */
    private static final float GREY_LEAF_BRIGHTNESS = 0.55F;

    /** Replaced as a whole after stitching, because chunk builder threads read it. */
    private static volatile Map<IIcon, IIcon> frostedIcons = Collections.emptyMap();

    /** The frosted copy of the icon, or null when the frost tint is enough for it. */
    public static IIcon get(IIcon icon) {
        return frostedIcons.get(icon);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onStitch(TextureStitchEvent.Pre event) {
        if (event.map.getTextureType() != 0) return;
        Map<IIcon, IIcon> icons = new IdentityHashMap<IIcon, IIcon>();
        for (Object entry : Block.blockRegistry) {
            Block block = (Block) entry;
            if (!(block instanceof BlockLeavesBase)) continue;
            for (int metadata = 0; metadata < METADATA_VALUES; metadata++) {
                IIcon icon;
                try {
                    icon = block.getIcon(2, metadata);
                } catch (RuntimeException e) {
                    // Some blocks only know the metadata they use.
                    continue;
                }
                if (!(icon instanceof TextureAtlasSprite)) continue;
                String name = icon.getIconName();
                addFrosted(event.map, icons, icon);
                // The block shows only one of the two at a time, depending on the graphics settings.
                addFrosted(event.map, icons, event.map.getTextureExtry(name.replace("_fancy", "_fast")));
                addFrosted(event.map, icons, event.map.getTextureExtry(name.replace("_fast", "_fancy")));
            }
        }
        frostedIcons = icons;
        Snowfall.debug("Registered " + icons.size() + " frosted leaf textures.");
    }

    private static void addFrosted(TextureMap map, Map<IIcon, IIcon> icons, IIcon icon) {
        if (icon == null || icons.containsKey(icon)) return;
        BufferedImage image = readColoured(icon.getIconName());
        if (image == null) return;
        String name = "snowfall:frosted/" + icon.getIconName()
            .replace(':', '/');
        TextureAtlasSprite sprite = new FrostedSprite(name, image);
        map.setTextureEntry(name, sprite);
        icons.put(icon, sprite);
    }

    /** The texture when it is a plain coloured one; animated and grey textures give null. */
    private static BufferedImage readColoured(String iconName) {
        ResourceLocation icon = new ResourceLocation(iconName);
        ResourceLocation file = new ResourceLocation(
            icon.getResourceDomain(),
            "textures/blocks/" + icon.getResourcePath() + ".png");
        try (InputStream stream = Minecraft.getMinecraft()
            .getResourceManager()
            .getResource(file)
            .getInputStream()) {
            BufferedImage source = ImageIO.read(stream);
            if (source == null || source.getWidth() != source.getHeight()) return null;
            // A picture with a palette can only store the colours it already has.
            BufferedImage image = new BufferedImage(source.getWidth(), source.getHeight(), BufferedImage.TYPE_INT_ARGB);
            image.setRGB(
                0,
                0,
                source.getWidth(),
                source.getHeight(),
                source.getRGB(0, 0, source.getWidth(), source.getHeight(), null, 0, source.getWidth()),
                0,
                source.getWidth());
            return frost(image) ? image : null;
        } catch (IOException e) {
            return null;
        }
    }

    /** Takes the colour out of the image. Returns false and keeps the image when it has none. */
    private static boolean frost(BufferedImage image) {
        float saturation = 0.0F;
        float brightness = 0.0F;
        int visible = 0;
        for (int x = 0; x < image.getWidth(); x++) {
            for (int y = 0; y < image.getHeight(); y++) {
                int color = image.getRGB(x, y);
                if (color >>> 24 == 0) continue;
                int max = Math.max(color >> 16 & 255, Math.max(color >> 8 & 255, color & 255));
                int min = Math.min(color >> 16 & 255, Math.min(color >> 8 & 255, color & 255));
                saturation += max == 0 ? 0.0F : (max - min) / (float) max;
                brightness += luminance(color);
                visible++;
            }
        }
        if (visible == 0 || saturation / visible < COLOURED_SATURATION || brightness == 0.0F) return false;
        float scale = GREY_LEAF_BRIGHTNESS / (brightness / visible);
        for (int x = 0; x < image.getWidth(); x++) {
            for (int y = 0; y < image.getHeight(); y++) {
                int color = image.getRGB(x, y);
                int grey = Math.min(255, Math.round(luminance(color) * scale * 255.0F));
                int frosted = SnowSupport
                    .blendFrostColor(color, grey << 16 | grey << 8 | grey, SnowSupport.LEAF_FROST_STRENGTH);
                image.setRGB(x, y, color & 0xFF000000 | frosted);
            }
        }
        return true;
    }

    private static float luminance(int color) {
        return ((color >> 16 & 255) * 0.299F + (color >> 8 & 255) * 0.587F + (color & 255) * 0.114F) / 255.0F;
    }

    private static final class FrostedSprite extends TextureAtlasSprite {

        private final BufferedImage image;

        FrostedSprite(String name, BufferedImage image) {
            super(name);
            this.image = image;
        }

        @Override
        public boolean hasCustomLoader(IResourceManager manager, ResourceLocation location) {
            return true;
        }

        @Override
        public boolean load(IResourceManager manager, ResourceLocation location) {
            GameSettings settings = Minecraft.getMinecraft().gameSettings;
            BufferedImage[] levels = new BufferedImage[1 + settings.mipmapLevels];
            levels[0] = this.image;
            this.loadSprite(levels, null, settings.anisotropicFiltering > 1);
            return false;
        }
    }
}
