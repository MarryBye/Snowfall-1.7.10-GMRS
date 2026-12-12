package com.marrybye.snowfall.common.handler;

import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemSpade;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.world.BlockEvent;

import com.marrybye.snowfall.Config;
import com.marrybye.snowfall.common.network.SnowInteractMessage;
import com.marrybye.snowfall.common.network.SnowfallNetwork;
import com.marrybye.snowfall.common.tile.TileEntitySnowCover;
import com.marrybye.snowfall.common.world.SnowLogging;
import com.marrybye.snowfall.common.world.SnowSupport;

import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;

/**
 * Snowlogging interactions. The client intercepts the right-click, cancels the vanilla action and asks the server to
 * put snow into the block or to scrape one layer off with a shovel. Breaking a block drops its snow as well.
 */
public class SnowInteractionHandler {

    private static final double MAX_DISTANCE_SQ = 64.0D;

    @SubscribeEvent
    public void onInteract(PlayerInteractEvent event) {
        if (event.action != PlayerInteractEvent.Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        if (!event.world.isRemote) {
            // The server only acts on validated packets, never on raw client interaction events.
            return;
        }
        EntityPlayer player = event.entityPlayer;
        if (player == null) {
            return;
        }
        ItemStack held = player.getCurrentEquippedItem();
        if (held == null) {
            return;
        }
        World world = event.world;
        int x = event.x;
        int y = event.y;
        int z = event.z;

        if (held.getItem() == Item.getItemFromBlock(Blocks.snow_layer)) {
            int targetY = y + 1;
            Block target = world.getBlock(x, targetY, z);
            if (!SnowLogging.isSnowloggable(target)) {
                targetY = y;
                target = world.getBlock(x, y, z);
            }
            if (!SnowLogging.isSnowloggable(target) || !SnowSupport.canSupportSnow(world, x, targetY - 1, z)) {
                return;
            }
            event.setCanceled(true);
            SnowfallNetwork.INSTANCE.sendToServer(new SnowInteractMessage(x, targetY, z, SnowInteractMessage.SNOWLOG));
        } else if (held.getItem() instanceof ItemSpade) {
            int targetY = y;
            if (!SnowLogging.isSnowlogged(world, x, targetY, z)) {
                targetY = y + 1;
                if (!SnowLogging.isSnowlogged(world, x, targetY, z)) {
                    return;
                }
            }
            event.setCanceled(true);
            SnowfallNetwork.INSTANCE.sendToServer(new SnowInteractMessage(x, targetY, z, SnowInteractMessage.SCRAPE));
        }
    }

    /** Runs on the server for a message validated by distance, held item and block type. */
    public static void handle(EntityPlayerMP player, int x, int y, int z, byte action) {
        World world = player.worldObj;
        if (world == null || world.isRemote) {
            return;
        }
        if (player.getDistanceSq(x + 0.5D, y + 0.5D, z + 0.5D) > MAX_DISTANCE_SQ) {
            return;
        }
        if (action == SnowInteractMessage.SNOWLOG) {
            handleSnowlog(player, world, x, y, z);
        } else if (action == SnowInteractMessage.SCRAPE) {
            handleScrape(player, world, x, y, z);
        }
    }

    private static void handleSnowlog(EntityPlayerMP player, World world, int x, int y, int z) {
        ItemStack held = player.getCurrentEquippedItem();
        if (held == null || held.getItem() != Item.getItemFromBlock(Blocks.snow_layer)) {
            return;
        }
        if (!SnowLogging.isSnowloggable(world.getBlock(x, y, z)) || !SnowSupport.canSupportSnow(world, x, y - 1, z)) {
            return;
        }
        if (!SnowLogging.snowlog(world, x, y, z)) {
            return;
        }
        world.playSoundEffect(x + 0.5D, y + 0.5D, z + 0.5D, "dig.snow", 1.0F, 1.0F);
        if (!player.capabilities.isCreativeMode) {
            held.stackSize--;
            if (held.stackSize <= 0) {
                player.inventory.setInventorySlotContents(player.inventory.currentItem, null);
            }
            player.inventory.markDirty();
            player.openContainer.detectAndSendChanges();
        }
    }

    private static void handleScrape(EntityPlayerMP player, World world, int x, int y, int z) {
        ItemStack held = player.getCurrentEquippedItem();
        if (held == null || !(held.getItem() instanceof ItemSpade)) {
            return;
        }
        if (!SnowLogging.isSnowlogged(world, x, y, z)) {
            return;
        }
        if (SnowLogging.removeLayers(world, x, y, z, 1) <= 0) {
            return;
        }
        world.playSoundEffect(x + 0.5D, y + 0.5D, z + 0.5D, "dig.snow", 1.0F, 1.0F);
        ItemStack snowball = new ItemStack(Items.snowball, 1);
        if (!player.inventory.addItemStackToInventory(snowball)) {
            player.dropPlayerItemWithRandomChoice(snowball, false);
        } else {
            player.inventory.markDirty();
            player.openContainer.detectAndSendChanges();
        }
    }

    /**
     * Player breaks remove the block and its tile entity before the drop list is built, so the snow is taken here,
     * while the tile entity still exists. Explosions keep their tile entity during the drop event below.
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onBreak(BlockEvent.BreakEvent event) {
        if (event.isCanceled() || !Config.enabled) {
            return;
        }
        EntityPlayer player = event.getPlayer();
        if (player != null && player.capabilities.isCreativeMode) {
            return;
        }
        SnowLogging.dropSnowOnBreak(event.world, event.x, event.y, event.z, event.block);
    }

    /** Breaking a snowlogged block drops the snow inside it together with the block itself. */
    @SubscribeEvent
    public void onHarvestDrops(BlockEvent.HarvestDropsEvent event) {
        if (!Config.enabled) {
            return;
        }
        TileEntitySnowCover cover = SnowLogging.snowAt(event.world, event.x, event.y, event.z);
        if (cover != null && cover.getLayers() > 0) {
            event.drops.add(new ItemStack(Items.snowball, cover.getLayers()));
        }
    }
}
