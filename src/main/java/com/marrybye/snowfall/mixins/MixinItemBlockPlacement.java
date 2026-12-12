package com.marrybye.snowfall.mixins;

import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.marrybye.snowfall.Config;
import com.marrybye.snowfall.common.world.SnowLogging;

/**
 * Vanilla refuses to send the block placement packet when a snow layer cannot be placed in the clicked position, which
 * is exactly the case for a plant, fence, door or anvil. The server never sees the interaction, so allow the packet
 * through for a supported target and let the server-side interaction handler add a visual snow layer.
 */
@Mixin(ItemBlock.class)
public class MixinItemBlockPlacement {

    @Inject(method = "func_150936_a", at = @At("HEAD"), cancellable = true)
    private void snowfall$allowSnowlogPlacement(World world, int x, int y, int z, int side, EntityPlayer player,
        ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
        if (stack == null || stack.getItem() != Item.getItemFromBlock(Blocks.snow_layer) || !Config.realSnowLogging) {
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
}
