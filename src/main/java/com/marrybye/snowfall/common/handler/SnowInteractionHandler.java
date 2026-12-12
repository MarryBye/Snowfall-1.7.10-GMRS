package com.marrybye.snowfall.common.handler;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;

import com.marrybye.snowfall.common.world.SnowLogging;
import com.marrybye.snowfall.common.world.SnowSupport;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;

/** Lets the player place a snow layer directly into a flower, grass block or fence. */
public class SnowInteractionHandler {

    @SubscribeEvent
    public void onInteract(PlayerInteractEvent event) {
        if (event.action != PlayerInteractEvent.Action.RIGHT_CLICK_BLOCK || event.entityPlayer == null) {
            return;
        }
        ItemStack held = event.entityPlayer.getCurrentEquippedItem();
        if (held == null || held.getItem() != Item.getItemFromBlock(Blocks.snow_layer)) {
            return;
        }
        World world = event.world;
        int x = event.x;
        int y = event.y;
        int z = event.z;

        int targetY = y + 1;
        Block target = world.getBlock(x, targetY, z);
        if (!SnowLogging.canSnowlog(target)) {
            targetY = y;
            target = world.getBlock(x, y, z);
        }
        if (!SnowLogging.canSnowlog(target) || !SnowSupport.canSupportSnow(world, x, targetY - 1, z)) {
            return;
        }

        event.setCanceled(true);
        if (world.isRemote) {
            return;
        }
        if (!SnowLogging.snowlog(world, x, targetY, z)) {
            return;
        }
        world.playSoundEffect(x + 0.5D, y + 0.5D, z + 0.5D, "dig.snow", 1.0F, 1.0F);
        if (!event.entityPlayer.capabilities.isCreativeMode) {
            held.stackSize--;
            if (held.stackSize <= 0) {
                event.entityPlayer.inventory.setInventorySlotContents(event.entityPlayer.inventory.currentItem, null);
            }
        }
    }
}
