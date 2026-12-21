package com.marrybye.snowfall.mixins.client;

import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.marrybye.snowfall.Config;
import com.marrybye.snowfall.client.SnowClientData;
import com.marrybye.snowfall.common.world.SnowLogging;

/**
 * Vanilla refuses to send the block placement packet when a snow layer cannot be placed in the clicked position, which
 * is exactly the case for a plant, fence, door or anvil. The server never sees the interaction, so allow the packet
 * through for a supported target and let the server-side interaction handler add a visual snow layer.
 *
 * Also predicts snowlogging on the client when placing a snowloggable block into a real snow layer so there is no
 * 1-tick empty flash before the server sync packet arrives.
 */
@Mixin(ItemBlock.class)
public class MixinItemBlockPlacement {

    @Unique
    private static final ThreadLocal<Integer> snowfall$replacedSnowLayers = new ThreadLocal<Integer>();

    @Inject(method = "func_150936_a", at = @At("HEAD"), cancellable = true)
    private void snowfall$allowSnowlogPlacement(World world, int x, int y, int z, int side, EntityPlayer player,
        ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
        if (stack == null || stack.getItem() != Item.getItemFromBlock(Blocks.snow_layer)
            || !Config.enabled
            || !Config.snowLogging
            || !Config.realSnowLogging) {
            return;
        }
        Block clicked = world.getBlock(x, y, z);
        int clickedMeta = world.getBlockMetadata(x, y, z);
        if (SnowLogging.canHoldSnow(clicked, clickedMeta)) {
            cir.setReturnValue(true);
            return;
        }
        if (side == 1) {
            Block above = world.getBlock(x, y + 1, z);
            int aboveMeta = world.getBlockMetadata(x, y + 1, z);
            if (SnowLogging.canHoldSnow(above, aboveMeta)) {
                cir.setReturnValue(true);
            }
        }
    }

    @Inject(method = "placeBlockAt", at = @At("HEAD"), remap = false)
    private void snowfall$captureReplacedSnow(ItemStack stack, EntityPlayer player, World world, int x, int y, int z,
        int side, float hitX, float hitY, float hitZ, int metadata, CallbackInfoReturnable<Boolean> cir) {
        if (!world.isRemote || !Config.enabled || !Config.snowLogging || !Config.realSnowLogging) {
            return;
        }
        Block existing = world.getBlock(x, y, z);
        if (existing == Blocks.snow_layer) {
            snowfall$replacedSnowLayers.set((world.getBlockMetadata(x, y, z) & 7) + 1);
        } else if (existing == Blocks.snow) {
            snowfall$replacedSnowLayers.set(8);
        } else {
            snowfall$replacedSnowLayers.remove();
        }
    }

    @Inject(method = "placeBlockAt", at = @At("RETURN"), remap = false)
    private void snowfall$predictClientSnowlog(ItemStack stack, EntityPlayer player, World world, int x, int y, int z,
        int side, float hitX, float hitY, float hitZ, int metadata, CallbackInfoReturnable<Boolean> cir) {
        if (!world.isRemote) {
            return;
        }
        Integer boxed = snowfall$replacedSnowLayers.get();
        snowfall$replacedSnowLayers.remove();
        int layers = boxed == null ? 0 : boxed.intValue();
        if (layers <= 0 || !cir.getReturnValue()) {
            return;
        }
        Block placed = world.getBlock(x, y, z);
        int placedMeta = world.getBlockMetadata(x, y, z);
        if (SnowLogging.canHoldSnow(placed, placedMeta)) {
            int clamped = Math.max(1, Math.min(SnowLogging.maxLayersForBlock(placed, placedMeta), layers));
            SnowClientData.set(x, y, z, clamped);
            world.markBlockRangeForRenderUpdate(x - 1, y - 1, z - 1, x + 1, y + 1, z + 1);
        }
    }
}
